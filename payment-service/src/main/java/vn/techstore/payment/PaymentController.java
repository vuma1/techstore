package vn.techstore.payment;

import vn.techstore.payment.PaymentDtos.ChargeRequest;
import vn.techstore.payment.PaymentDtos.PaymentResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/charge")
    public PaymentResponse charge(@Valid @RequestBody ChargeRequest request,
                                  @AuthenticationPrincipal Jwt jwt) {
        return payments.charge(request, jwt.getSubject());
    }

    @GetMapping("/order/{orderId}")
    public PaymentResponse getByOrder(@PathVariable long orderId,
                                      @AuthenticationPrincipal Jwt jwt) {
        return payments.getByOrderId(orderId, jwt.getSubject());
    }

    @PostMapping("/order/{orderId}/confirm")
    public PaymentResponse confirmTransfer(@PathVariable long orderId,
                                           @AuthenticationPrincipal Jwt jwt) {
        return payments.confirmTransfer(orderId, jwt.getSubject());
    }

    @PostMapping("/order/{orderId}/cancel")
    public PaymentResponse cancelOrderPayment(@PathVariable long orderId,
                                              @AuthenticationPrincipal Jwt jwt) {
        return payments.cancelByOrderId(orderId, jwt.getSubject());
    }

    @GetMapping("/mine")
    public List<PaymentResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return payments.mine(jwt.getSubject());
    }
}
