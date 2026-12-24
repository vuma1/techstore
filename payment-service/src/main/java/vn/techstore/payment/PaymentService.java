package vn.techstore.payment;

import vn.techstore.payment.PaymentDtos.ChargeRequest;
import vn.techstore.payment.PaymentDtos.PaymentResponse;
import vn.techstore.payment.PaymentDtos.VietQrInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class PaymentService {
    private final PaymentRepository payments;
    private final String bankId;
    private final String bankName;
    private final String accountNo;
    private final String accountName;
    private final String template;

    @Autowired
    public PaymentService(
            PaymentRepository payments,
            @Value("${app.vietqr.bank-id:ICB}") String bankId,
            @Value("${app.vietqr.bank-name:VietinBank}") String bankName,
            @Value("${app.vietqr.account-no:108876543210}") String accountNo,
            @Value("${app.vietqr.account-name:TECHSTORE DEMO}") String accountName,
            @Value("${app.vietqr.template:compact2}") String template) {
        this.payments = payments;
        this.bankId = bankId.trim();
        this.bankName = bankName.trim();
        this.accountNo = accountNo.trim();
        this.accountName = accountName.trim();
        this.template = template.trim();
    }

    public PaymentService(PaymentRepository payments) {
        this(payments, "ICB", "VietinBank", "108876543210", "TECHSTORE DEMO", "compact2");
    }

    public PaymentResponse charge(ChargeRequest request, String customerEmail) {
        Payment payment = payments.findByOrderId(request.orderId())
                .map(existing -> {
                    if (!existing.getCustomerEmail().equalsIgnoreCase(customerEmail)
                            || existing.getAmount().compareTo(request.amount()) != 0
                            || !Objects.equals(existing.getPaymentMethod(), request.paymentMethod())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "The order already has a payment with different details.");
                    }
                    return existing;
                })
                .orElseGet(() -> payments.save(
                        new Payment(request.orderId(), customerEmail, request.amount(), request.paymentMethod())));
        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getByOrderId(long orderId, String customerEmail) {
        Payment payment = findOwnedOrderPayment(orderId, customerEmail);
        return toResponse(payment);
    }

    public PaymentResponse confirmTransfer(long orderId, String customerEmail) {
        Payment payment = findOwnedOrderPayment(orderId, customerEmail);
        if ("PAID".equals(payment.getStatus())) {
            return toResponse(payment);
        }
        boolean awaitingVietQr = "VIETQR_TRANSFER".equals(payment.getPaymentMethod())
                && "AWAITING_TRANSFER".equals(payment.getStatus());
        boolean pendingCod = "CASH_ON_DELIVERY".equals(payment.getPaymentMethod())
                && "PENDING".equals(payment.getStatus());
        if (!awaitingVietQr && !pendingCod) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only pending VietQR or COD payments can be confirmed.");
        }
        payment.markPaid();
        return toResponse(payments.save(payment));
    }

    public PaymentResponse cancelByOrderId(long orderId, String customerEmail) {
        Payment payment = findOwnedOrderPayment(orderId, customerEmail);
        if ("CANCELLED".equals(payment.getStatus()) || "REFUNDED".equals(payment.getStatus())) {
            return toResponse(payment);
        }
        payment.markCancelledOrRefunded();
        return toResponse(payments.save(payment));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> mine(String customerEmail) {
        return payments.findByCustomerEmailOrderByCreatedAtDesc(customerEmail)
                .stream().map(this::toResponse).toList();
    }

    private Payment findOwnedOrderPayment(long orderId, String customerEmail) {
        Payment payment = payments.findByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        if (!payment.getCustomerEmail().equalsIgnoreCase(customerEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You cannot access another customer's payment.");
        }
        return payment;
    }

    private PaymentResponse toResponse(Payment payment) {
        VietQrInfo qr = "VIETQR_TRANSFER".equals(payment.getPaymentMethod())
                ? buildVietQr(payment)
                : null;
        return PaymentResponse.from(payment, qr);
    }

    private VietQrInfo buildVietQr(Payment payment) {
        long amountVnd = payment.getAmount().setScale(0, RoundingMode.HALF_UP).longValue();
        String content = "TECHSTORE DH" + payment.getOrderId();
        String encodedContent = URLEncoder.encode(content, StandardCharsets.UTF_8);
        String encodedName = URLEncoder.encode(accountName, StandardCharsets.UTF_8);
        String qrUrl = String.format(
                "https://img.vietqr.io/image/%s-%s-%s.png?amount=%d&addInfo=%s&accountName=%s",
                URLEncoder.encode(bankId, StandardCharsets.UTF_8),
                URLEncoder.encode(accountNo, StandardCharsets.UTF_8),
                URLEncoder.encode(template, StandardCharsets.UTF_8),
                amountVnd,
                encodedContent,
                encodedName
        );
        return new VietQrInfo(bankId, bankName, accountNo, accountName, amountVnd, content, qrUrl);
    }
}
