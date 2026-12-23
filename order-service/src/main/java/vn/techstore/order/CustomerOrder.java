package vn.techstore.order;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customer_orders")
public class CustomerOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254)
    private String customerEmail;

    @Column(length = 100)
    private String recipientName;

    @Column(length = 20)
    private String phone;

    @Column(length = 500)
    private String shippingAddress;

    @Column(length = 500)
    private String deliveryNote;

    @Column(length = 30)
    private String paymentMethod;

    @Column(precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(precision = 12, scale = 2)
    private BigDecimal shippingFee;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(nullable = false, length = 20)
    private String status;

    @Column
    private Long paymentId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_lines", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "line_number")
    private List<OrderLine> items = new ArrayList<>();

    protected CustomerOrder() {
    }

    public CustomerOrder(String customerEmail, String recipientName, String phone, String shippingAddress,
                         String deliveryNote, String paymentMethod, BigDecimal subtotal, BigDecimal shippingFee,
                         BigDecimal total, List<OrderLine> items) {
        this.customerEmail = customerEmail;
        this.recipientName = recipientName;
        this.phone = phone;
        this.shippingAddress = shippingAddress;
        this.deliveryNote = deliveryNote;
        this.paymentMethod = paymentMethod;
        this.subtotal = subtotal;
        this.shippingFee = shippingFee;
        this.total = total;
        this.items = new ArrayList<>(items);
        this.status = "PENDING";
        this.createdAt = Instant.now();
    }

    public void markConfirmed(Long paymentId) {
        this.paymentId = paymentId;
        this.status = "CONFIRMED";
    }

    public void markAwaitingPayment(Long paymentId) {
        this.paymentId = paymentId;
        this.status = "AWAITING_PAYMENT";
    }

    public void markPaid(Long paymentId) {
        this.paymentId = paymentId;
        this.status = "PAID";
    }

    public void markShipping() {
        this.status = "SHIPPING";
    }

    public void markDelivered() {
        this.status = "DELIVERED";
    }

    public void markCancelled() {
        this.status = "CANCELLED";
    }

    public void markFailed() {
        this.status = "PAYMENT_FAILED";
    }

    public Long getId() { return id; }
    public String getCustomerEmail() { return customerEmail; }
    public String getRecipientName() { return recipientName; }
    public String getPhone() { return phone; }
    public String getShippingAddress() { return shippingAddress; }
    public String getDeliveryNote() { return deliveryNote; }
    public String getPaymentMethod() { return paymentMethod; }
    public BigDecimal getSubtotal() { return subtotal != null ? subtotal : total; }
    public BigDecimal getShippingFee() { return shippingFee != null ? shippingFee : BigDecimal.ZERO; }
    public BigDecimal getTotal() { return total; }
    public String getStatus() { return status; }
    public Long getPaymentId() { return paymentId; }
    public Instant getCreatedAt() { return createdAt; }
    public List<OrderLine> getItems() { return List.copyOf(items); }
}
