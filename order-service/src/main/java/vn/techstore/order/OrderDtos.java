package vn.techstore.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record OrderItemRequest(@Positive long productId, @Positive @Max(100) int quantity) {
    }

    public record PlaceOrderRequest(
            @NotEmpty @Size(max = 30) List<@Valid OrderItemRequest> items,
            @NotBlank @Size(max = 100) String recipientName,
            @NotBlank @Pattern(regexp = "[0-9+(). -]{8,20}") String phone,
            @NotBlank @Size(max = 500) String shippingAddress,
            @Size(max = 500) String deliveryNote,
            @NotBlank @Pattern(regexp = "CASH_ON_DELIVERY|ONLINE_SIMULATED") String paymentMethod) {
    }

    public record ProductInfo(Long id, String slug, String name, String category,
                              String description, BigDecimal price, int stock, String imageUrl) {
    }

    public record PaymentRequest(Long orderId, BigDecimal amount, String paymentMethod) {
    }

    public record PaymentInfo(Long id, Long orderId, BigDecimal amount, String paymentMethod,
                              String status, Instant createdAt) {
    }

    public record OrderLineResponse(Long productId, String productName, BigDecimal unitPrice, int quantity) {
        static OrderLineResponse from(OrderLine line) {
            return new OrderLineResponse(line.getProductId(), line.getProductName(),
                    line.getUnitPrice(), line.getQuantity());
        }
    }

    public record UpdateOrderStatusRequest(
            @NotBlank @Pattern(regexp = "SHIPPING|DELIVERED|CANCELLED") String status) {
    }

    public record OrderResponse(Long id, String customerEmail, String recipientName, String phone,
                                String shippingAddress, String deliveryNote, String paymentMethod,
                                BigDecimal subtotal, BigDecimal shippingFee, BigDecimal total,
                                String status, Long paymentId, Instant createdAt,
                                List<OrderLineResponse> items) {
        static OrderResponse from(CustomerOrder order) {
            return new OrderResponse(order.getId(), order.getCustomerEmail(), order.getRecipientName(),
                    order.getPhone(), order.getShippingAddress(), order.getDeliveryNote(),
                    order.getPaymentMethod(), order.getSubtotal(), order.getShippingFee(), order.getTotal(),
                    order.getStatus(), order.getPaymentId(), order.getCreatedAt(),
                    order.getItems().stream().map(OrderLineResponse::from).toList());
        }
    }
}
