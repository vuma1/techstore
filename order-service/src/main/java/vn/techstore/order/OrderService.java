package vn.techstore.order;

import vn.techstore.order.OrderDtos.OrderItemRequest;
import vn.techstore.order.OrderDtos.OrderResponse;
import vn.techstore.order.OrderDtos.PaymentInfo;
import vn.techstore.order.OrderDtos.PaymentRequest;
import vn.techstore.order.OrderDtos.PlaceOrderRequest;
import vn.techstore.order.OrderDtos.ProductInfo;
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
import java.util.Locale;
import java.util.Set;

@Service
public class OrderService {
    public static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("2000000");
    public static final BigDecimal STANDARD_SHIPPING_FEE = new BigDecimal("30000");
    private static final Set<String> CANCELLABLE_STATUSES = Set.of("CONFIRMED", "PAID");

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
            boolean cashOnDelivery = "CASH_ON_DELIVERY".equals(request.paymentMethod());
            String expectedPaymentStatus = cashOnDelivery ? "PENDING" : "SIMULATED";
            if (payment == null || !request.paymentMethod().equals(payment.paymentMethod())
                    || !expectedPaymentStatus.equals(payment.status())) {
                order.markFailed();
                orders.save(order);
                releaseReservations(reservations);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The payment service did not confirm the selected payment method.");
            }
            if (cashOnDelivery) {
                order.markConfirmed(payment.id());
                return OrderDtos.OrderResponse.from(orders.save(order));
            }
            order.markPaid(payment.id());
            return OrderDtos.OrderResponse.from(orders.save(order));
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

    public OrderResponse cancel(long id, String customerEmail, boolean isAdmin) {
        CustomerOrder order = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (!isAdmin && !order.getCustomerEmail().equalsIgnoreCase(customerEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot cancel another customer's order.");
        }
        if (!CANCELLABLE_STATUSES.contains(order.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only confirmed or paid orders before shipping can be cancelled.");
        }
        List<InventoryReservation> toRelease = order.getItems().stream()
                .map(line -> new InventoryReservation(line.getProductId(), line.getQuantity()))
                .toList();
        releaseReservations(toRelease);
        order.markCancelled();
        return OrderDtos.OrderResponse.from(orders.save(order));
    }

    public OrderResponse updateStatus(long id, String rawStatus) {
        CustomerOrder order = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        String targetStatus = rawStatus.trim().toUpperCase(Locale.ROOT);
        String current = order.getStatus();
        if (current.equals(targetStatus)) {
            return OrderDtos.OrderResponse.from(order);
        }
        if (Set.of("CANCELLED", "DELIVERED", "PAYMENT_FAILED").contains(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot change status of an order that is already " + current + ".");
        }
        switch (targetStatus) {
            case "SHIPPING" -> {
                if (!CANCELLABLE_STATUSES.contains(current)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Order must be CONFIRMED or PAID before shipping.");
                }
                order.markShipping();
            }
            case "DELIVERED" -> {
                if (!Set.of("CONFIRMED", "PAID", "SHIPPING").contains(current)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Order cannot be marked delivered from status " + current + ".");
                }
                order.markDelivered();
            }
            case "CANCELLED" -> {
                if (!CANCELLABLE_STATUSES.contains(current)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Only confirmed or paid orders before shipping can be cancelled.");
                }
                List<InventoryReservation> toRelease = order.getItems().stream()
                        .map(line -> new InventoryReservation(line.getProductId(), line.getQuantity()))
                        .toList();
                releaseReservations(toRelease);
                order.markCancelled();
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported target status: " + targetStatus);
        }
        return OrderDtos.OrderResponse.from(orders.save(order));
    }

    public List<OrderResponse> mine(String customerEmail) {
        return orders.findByCustomerEmailOrderByCreatedAtDesc(customerEmail)
                .stream().map(OrderDtos.OrderResponse::from).toList();
    }

    public List<OrderResponse> all() {
        return orders.findAllByOrderByCreatedAtDesc()
                .stream().map(OrderDtos.OrderResponse::from).toList();
    }

    public OrderResponse get(long id, String customerEmail, boolean isAdmin) {
        CustomerOrder order = orders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (!isAdmin && !order.getCustomerEmail().equalsIgnoreCase(customerEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access another customer's order.");
        }
        return OrderDtos.OrderResponse.from(order);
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
