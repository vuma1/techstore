package vn.techstore.payment;

import vn.techstore.payment.PaymentDtos.ChargeRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {
    private final PaymentRepository repository = mock(PaymentRepository.class);
    private final PaymentService service = new PaymentService(repository);

    @Test
    void createsSimulatedOnlinePaymentForOrderOwner() {
        when(repository.findByOrderId(42L)).thenReturn(Optional.empty());
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.charge(new ChargeRequest(
                42L, new BigDecimal("1250.00"), "ONLINE_SIMULATED"), "buyer@example.com");

        assertEquals(42L, result.orderId());
        assertEquals(new BigDecimal("1250.00"), result.amount());
        assertEquals("ONLINE_SIMULATED", result.paymentMethod());
        assertEquals("SIMULATED", result.status());
        verify(repository).save(any(Payment.class));
    }

    @Test
    void recordsCashOnDeliveryAsPending() {
        when(repository.findByOrderId(42L)).thenReturn(Optional.empty());
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.charge(new ChargeRequest(
                42L, new BigDecimal("1250.00"), "CASH_ON_DELIVERY"), "buyer@example.com");

        assertEquals("CASH_ON_DELIVERY", result.paymentMethod());
        assertEquals("PENDING", result.status());
    }

    @Test
    void doesNotAllowAnotherCustomerToReuseOrderPayment() {
        Payment existing = new Payment(
                42L, "owner@example.com", new BigDecimal("1250.00"), "ONLINE_SIMULATED");
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(existing));

        assertThrows(ResponseStatusException.class,
                () -> service.charge(new ChargeRequest(
                        42L, new BigDecimal("1250.00"), "ONLINE_SIMULATED"), "other@example.com"));
    }

    @Test
    void doesNotAllowChangingPaymentMethodForExistingOrder() {
        Payment existing = new Payment(
                42L, "owner@example.com", new BigDecimal("1250.00"), "ONLINE_SIMULATED");
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(existing));

        assertThrows(ResponseStatusException.class,
                () -> service.charge(new ChargeRequest(
                        42L, new BigDecimal("1250.00"), "CASH_ON_DELIVERY"), "owner@example.com"));
    }
}
