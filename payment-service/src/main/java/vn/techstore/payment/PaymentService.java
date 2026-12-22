package vn.techstore.payment;

import vn.techstore.payment.PaymentDtos.ChargeRequest;
import vn.techstore.payment.PaymentDtos.PaymentResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class PaymentService {
    private final PaymentRepository payments;

    public PaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    public PaymentResponse charge(ChargeRequest request, String customerEmail) {
        return payments.findByOrderId(request.orderId())
                .map(existing -> {
                    if (!existing.getCustomerEmail().equals(customerEmail)
                            || existing.getAmount().compareTo(request.amount()) != 0
                            || !Objects.equals(existing.getPaymentMethod(), request.paymentMethod())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "The order already has a payment with different details.");
                    }
                    return PaymentResponse.from(existing);
                })
                .orElseGet(() -> PaymentResponse.from(payments.save(
                        new Payment(request.orderId(), customerEmail, request.amount(), request.paymentMethod()))));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> mine(String customerEmail) {
        return payments.findByCustomerEmailOrderByCreatedAtDesc(customerEmail)
                .stream().map(PaymentResponse::from).toList();
    }
}
