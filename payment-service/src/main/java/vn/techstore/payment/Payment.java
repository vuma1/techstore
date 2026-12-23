package vn.techstore.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long orderId;

    @Column(nullable = false, length = 254)
    private String customerEmail;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(length = 30)
    private String paymentMethod;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column
    private Instant updatedAt;

    protected Payment() {
    }

    public Payment(Long orderId, String customerEmail, BigDecimal amount, String paymentMethod) {
        this.orderId = orderId;
        this.customerEmail = customerEmail;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.status = initialStatusFor(paymentMethod);
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    private static String initialStatusFor(String method) {
        if ("CASH_ON_DELIVERY".equals(method)) {
            return "PENDING";
        }
        if ("VIETQR_TRANSFER".equals(method)) {
            return "AWAITING_TRANSFER";
        }
        return "SIMULATED";
    }

    public void markPaid() {
        this.status = "PAID";
        this.updatedAt = Instant.now();
    }

    public void markCancelledOrRefunded() {
        if ("PAID".equals(this.status) || "SIMULATED".equals(this.status)) {
            this.status = "REFUNDED";
        } else {
            this.status = "CANCELLED";
        }
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getCustomerEmail() { return customerEmail; }
    public BigDecimal getAmount() { return amount; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt != null ? updatedAt : createdAt; }
}
