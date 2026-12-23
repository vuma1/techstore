package vn.techstore.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public final class PaymentDtos {
    private PaymentDtos() {
    }

    public record ChargeRequest(
            @NotNull @Positive Long orderId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank @Pattern(regexp = "CASH_ON_DELIVERY|VIETQR_TRANSFER|ONLINE_SIMULATED")
            String paymentMethod) {
    }

    public record VietQrInfo(
            String bankId,
            String bankName,
            String accountNo,
            String accountName,
            long amount,
            String transferContent,
            String qrImageUrl) {
    }

    public record PaymentResponse(
            Long id,
            Long orderId,
            BigDecimal amount,
            String paymentMethod,
            String status,
            Instant createdAt,
            VietQrInfo vietQr) {
        static PaymentResponse from(Payment payment, VietQrInfo vietQr) {
            return new PaymentResponse(payment.getId(), payment.getOrderId(), payment.getAmount(),
                    payment.getPaymentMethod(), payment.getStatus(), payment.getCreatedAt(), vietQr);
        }
    }
}
