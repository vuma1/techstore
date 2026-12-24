package vn.techstore.order;

import vn.techstore.order.OrderDtos.OrderItemRequest;
import vn.techstore.order.OrderDtos.OrderResponse;
import vn.techstore.order.OrderDtos.PaymentInfo;
import vn.techstore.order.OrderDtos.PaymentRequest;
import vn.techstore.order.OrderDtos.PlaceOrderRequest;
import vn.techstore.order.OrderDtos.ProductInfo;
import vn.techstore.order.OrderDtos.VietQrInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    public static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("2000000");
    public static final BigDecimal STANDARD_SHIPPING_FEE = new BigDecimal("30000");
    private static final Set<String> CANCELLABLE_STATUSES = Set.of("CONFIRMED", "AWAITING_PAYMENT", "PAID");
    private static final Set<String> SHIPPABLE_STATUSES = Set.of("CONFIRMED", "PAID");

    private final OrderRepository orders;
    private final RestClient restClient;
    private final String catalogUrl;
    private final String inventoryUrl;
    private final String paymentUrl;
    private final String inventoryToken;

    @Autowired
    public OrderService(OrderRepository orders, RestClient.Builder restClientBuilder,
                        @Value("${services.catalog.url}") String catalogUrl,
                        @Value("${services.inventory.url}") String inventoryUrl,
                        @Value("${services.payment.url}") String paymentUrl,
                        @Value("${services.inventory.token}") String inventoryToken) {
        this(orders, configureRestClient(restClientBuilder), catalogUrl, inventoryUrl, paymentUrl, inventoryToken);
    }

    OrderService(OrderRepository orders, RestClient restClient,
                 String catalogUrl, String inventoryUrl, String paymentUrl, String inventoryToken) {
        this.orders = orders;
        this.restClient = restClient;
        this.catalogUrl = catalogUrl;
        this.inventoryUrl = inventoryUrl;
        this.paymentUrl = paymentUrl;
        this.inventoryToken = inventoryToken;
    }

    private static RestClient configureRestClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        return builder.requestFactory(requestFactory).build();
    }

    public static BigDecimal calculateShippingFee(BigDecimal subtotal) {
        return subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0 ? BigDecimal.ZERO : STANDARD_SHIPPING_FEE;
    }

    public OrderResponse place(PlaceOrderRequest request, String customerEmail, String accessToken) {
        List<InventoryReservation> reservations = new ArrayList<>();
        List<OrderLine> lines = new ArrayList<>();
        try {
            for (OrderItemRequest item : request.items()) {
                lines.add(reserveInventory(item, reservations, accessToken));
            }
        } catch (ResponseStatusException exception) {
            releaseReservations(reservations);
            throw exception;
        }
        BigDecimal subtotal = lines.stream()
                .map(line -> line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shippingFee = calculateShippingFee(subtotal);
        BigDecimal total = subtotal.add(shippingFee);

        CustomerOrder order;
        try {
            order = orders.save(new CustomerOrder(customerEmail, request.recipientName().trim(),
                    request.phone().trim(), request.shippingAddress().trim(),
                    request.deliveryNote() == null ? null : request.deliveryNote().trim(),
                    request.paymentMethod(), subtotal, shippingFee, total, lines));
        } catch (DataAccessException exception) {
            releaseReservations(reservations);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "The order could not be saved.", exception);
        }
        try {
            PaymentInfo payment = restClient.post()
                    .uri(paymentUrl + "/payments/charge")
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .body(new PaymentRequest(order.getId(), total, request.paymentMethod()))
                    .retrieve()
                    .body(PaymentInfo.class);
            String expectedPaymentStatus = expectedInitialPaymentStatus(request.paymentMethod());
            if (payment == null || !request.paymentMethod().equals(payment.paymentMethod())
                    || !expectedPaymentStatus.equals(payment.status())) {
                order.markFailed();
                orders.save(order);
                releaseReservations(reservations);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The payment service did not confirm the selected payment method.");
            }
            if ("CASH_ON_DELIVERY".equals(request.paymentMethod())) {
                order.markConfirmed(payment.id());
                return OrderResponse.from(orders.save(order));
            }
            if ("VIETQR_TRANSFER".equals(request.paymentMethod())) {
                order.markAwaitingPayment(payment.id());
                return OrderResponse.from(orders.save(order), payment.vietQr());
            }
            order.markPaid(payment.id());
            return OrderResponse.from(orders.save(order));
        } catch (RestClientResponseException exception) {
            order.markFailed();
            orders.save(order);
            releaseReservations(reservations);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The payment service could not process this order.", exception);
        } catch (RestClientException exception) {
            order.markFailed();
            orders.save(order);
            releaseReservations(reservations);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The payment service is unavailable.", exception);
        }
    }

    private static String expectedInitialPaymentStatus(String method) {
        if ("CASH_ON_DELIVERY".equals(method)) {
            return "PENDING";
        }
        if ("VIETQR_TRANSFER".equals(method)) {
            return "AWAITING_TRANSFER";
        }
        return "SIMULATED";
    }

    public VietQrInfo getPaymentQr(long id, String customerEmail, String accessToken) {
        CustomerOrder order = findOwnedOrder(id, customerEmail);
        if (!"VIETQR_TRANSFER".equals(order.getPaymentMethod())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This order does not use VietQR bank transfer.");
        }
        try {
            PaymentInfo payment = restClient.get()
                    .uri(paymentUrl + "/payments/order/{orderId}", order.getId())
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(PaymentInfo.class);
            if (payment == null || payment.vietQr() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The payment service did not return VietQR details.");
            }
            return payment.vietQr();
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Unable to load VietQR details from the payment service.", exception);
        }
    }

    public OrderResponse confirmPayment(long id, String customerEmail, String accessToken) {
        CustomerOrder order = findOwnedOrder(id, customerEmail);
        if ("PAID".equals(order.getStatus())) {
            return OrderResponse.from(order);
        }
        if (!"AWAITING_PAYMENT".equals(order.getStatus())
                || !"VIETQR_TRANSFER".equals(order.getPaymentMethod())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only orders awaiting VietQR transfer can be confirmed.");
        }
        try {
            PaymentInfo payment = restClient.post()
                    .uri(paymentUrl + "/payments/order/{orderId}/confirm", order.getId())
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(PaymentInfo.class);
            if (payment == null || !"PAID".equals(payment.status())) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The payment service did not confirm transfer completion.");
            }
            order.markPaid(payment.id());
            return OrderResponse.from(orders.save(order), payment.vietQr());
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The payment service could not confirm transfer completion.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The payment service is unavailable.", exception);
        }
    }

    public OrderResponse startShipping(long id, String customerEmail) {
        CustomerOrder order = findOwnedOrder(id, customerEmail);
        if ("SHIPPING".equals(order.getStatus())) {
            return OrderResponse.from(order);
        }
        if (!SHIPPABLE_STATUSES.contains(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ có thể bàn giao vận chuyển cho đơn hàng đã xác nhận hoặc đã thanh toán.");
        }
        order.markShipping();
        return OrderResponse.from(orders.save(order));
    }

    public OrderResponse confirmDelivery(long id, String customerEmail, String accessToken) {
        CustomerOrder order = findOwnedOrder(id, customerEmail);
        if ("DELIVERED".equals(order.getStatus())) {
            return OrderResponse.from(order);
        }
        if (!"SHIPPING".equals(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ có thể xác nhận đã nhận hàng khi đơn đang trong quá trình giao.");
        }
        if ("CASH_ON_DELIVERY".equals(order.getPaymentMethod())
                && order.getPaymentId() != null && accessToken != null && !accessToken.isBlank()) {
            try {
                restClient.post()
                        .uri(paymentUrl + "/payments/order/{orderId}/confirm", order.getId())
                        .headers(headers -> headers.setBearerAuth(accessToken))
                        .retrieve()
                        .toBodilessEntity();
            } catch (RestClientException exception) {
                log.warn("Could not update COD payment status on delivery for order {}: {}",
                        order.getId(), exception.getMessage());
            }
        }
        order.markDelivered();
        return OrderResponse.from(orders.save(order));
    }

    public OrderResponse cancel(long id, String customerEmail) {
        return cancel(id, customerEmail, null);
    }

    public OrderResponse cancel(long id, String customerEmail, String accessToken) {
        CustomerOrder order = findOwnedOrder(id, customerEmail);
        if (!CANCELLABLE_STATUSES.contains(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only confirmed, awaiting-payment, or paid orders before shipping can be cancelled.");
        }
        List<InventoryReservation> toRelease = order.getItems().stream()
                .map(line -> new InventoryReservation(line.getProductId(), line.getQuantity()))
                .toList();
        releaseReservations(toRelease);
        if (order.getPaymentId() != null && accessToken != null && !accessToken.isBlank()) {
            try {
                restClient.post()
                        .uri(paymentUrl + "/payments/order/{orderId}/cancel", order.getId())
                        .headers(headers -> headers.setBearerAuth(accessToken))
                        .retrieve()
                        .toBodilessEntity();
            } catch (RestClientException exception) {
                log.warn("Could not update cancelled payment status for order {}: {}",
                        order.getId(), exception.getMessage());
            }
        }
        order.markCancelled();
        return OrderResponse.from(orders.save(order));
    }

    public List<OrderResponse> mine(String customerEmail) {
        return orders.findByCustomerEmailOrderByCreatedAtDesc(customerEmail)
                .stream().map(OrderResponse::from).toList();
    }

    public OrderResponse get(long id, String customerEmail) {
        return OrderResponse.from(findOwnedOrder(id, customerEmail));
    }

    private CustomerOrder findOwnedOrder(long id, String customerEmail) {
        CustomerOrder order = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (!order.getCustomerEmail().equalsIgnoreCase(customerEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access another customer's order.");
        }
        return order;
    }

    private OrderLine reserveInventory(OrderItemRequest item, List<InventoryReservation> reservations,
                                       String accessToken) {
        try {
            restClient.post()
                    .uri(inventoryUrl + "/internal/inventory/{id}/reserve", item.productId())
                    .header("X-Internal-Token", inventoryToken)
                    .body(java.util.Map.of("quantity", item.quantity()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Inventory for product " + item.productId() + " is not available.", exception);
            }
            if (exception.getStatusCode().value() == HttpStatus.CONFLICT.value()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "There is not enough stock for product " + item.productId() + ".", exception);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The inventory service could not reserve stock.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The inventory service is unavailable.", exception);
        }
        reservations.add(new InventoryReservation(item.productId(), item.quantity()));

        ProductInfo product;
        try {
            product = restClient.get()
                    .uri(catalogUrl + "/products/{id}", item.productId())
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(ProductInfo.class);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Product " + item.productId() + " is no longer available.", exception);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The catalog service could not return product details.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The catalog service is unavailable.", exception);
        }
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The catalog service returned no product details.");
        }
        return new OrderLine(product.id(), product.name(), product.price(), item.quantity());
    }

    private void releaseReservations(List<InventoryReservation> reservations) {
        for (InventoryReservation reservation : reservations) {
            try {
                restClient.post()
                        .uri(inventoryUrl + "/internal/inventory/{id}/release", reservation.productId())
                        .header("X-Internal-Token", inventoryToken)
                        .body(java.util.Map.of("quantity", reservation.quantity()))
                        .retrieve()
                        .toBodilessEntity();
            } catch (RestClientException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Inventory could not be restored after the order failed; manual reconciliation is required.",
                        exception);
            }
        }
    }

    private record InventoryReservation(long productId, int quantity) {
    }
}
