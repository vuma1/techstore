package vn.techstore.payment;

import vn.techstore.payment.PaymentDtos.ChargeRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {
    private final PaymentRepository repository = mock(PaymentRepository.class);
    private final PaymentService service = new PaymentService(
            repository, "ICB", "VietinBank", "108876543210", "VU MA", "compact2");

    @Test
    void createsVietQrTransferWithDynamicQrUrlAndConfirmableStatus() {
        when(repository.findByOrderId(42L)).thenReturn(Optional.empty());
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.charge(new ChargeRequest(
                42L, new BigDecimal("2500000.00"), "VIETQR_TRANSFER"), "buyer@gmail.com");

        assertEquals(42L, result.orderId());
        assertEquals("VIETQR_TRANSFER", result.paymentMethod());
        assertEquals("AWAITING_TRANSFER", result.status());
        assertNotNull(result.vietQr());
        assertEquals("ICB", result.vietQr().bankId());
        assertEquals("108876543210", result.vietQr().accountNo());
        assertEquals(2500000L, result.vietQr().amount());
        assertEquals("TECHSTORE DH42", result.vietQr().transferContent());
        assertTrue(result.vietQr().qrImageUrl().startsWith("https://img.vietqr.io/image/ICB-108876543210-compact2.png"));
        verify(repository).save(any(Payment.class));
    }

    @Test
    void confirmTransferMarksAwaitingVietQrPaymentAsPaid() {
        Payment payment = new Payment(42L, "buyer@gmail.com", new BigDecimal("1500000.00"), "VIETQR_TRANSFER");
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(payment));
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var confirmed = service.confirmTransfer(42L, "buyer@gmail.com");

        assertEquals("PAID", confirmed.status());
    }

    @Test
    void cancelMarksPendingAsCancelledAndPaidAsRefunded() {
        Payment awaiting = new Payment(42L, "buyer@gmail.com", new BigDecimal("1500000.00"), "VIETQR_TRANSFER");
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(awaiting));
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        assertEquals("CANCELLED", service.cancelByOrderId(42L, "buyer@gmail.com").status());

        Payment paid = new Payment(43L, "buyer@gmail.com", new BigDecimal("1500000.00"), "VIETQR_TRANSFER");
        paid.markPaid();
        when(repository.findByOrderId(43L)).thenReturn(Optional.of(paid));
        assertEquals("REFUNDED", service.cancelByOrderId(43L, "buyer@gmail.com").status());
    }

    @Test
    void recordsCashOnDeliveryAsPendingWithoutQr() {
        when(repository.findByOrderId(42L)).thenReturn(Optional.empty());
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.charge(new ChargeRequest(
                42L, new BigDecimal("1250.00"), "CASH_ON_DELIVERY"), "buyer@example.com");

        assertEquals("CASH_ON_DELIVERY", result.paymentMethod());
        assertEquals("PENDING", result.status());
        assertNull(result.vietQr());
    }

    @Test
    void confirmMarksPendingCashOnDeliveryAsPaidUponDelivery() {
        Payment payment = new Payment(45L, "buyer@example.com", new BigDecimal("1250.00"), "CASH_ON_DELIVERY");
        when(repository.findByOrderId(45L)).thenReturn(Optional.of(payment));
        when(repository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var confirmed = service.confirmTransfer(45L, "buyer@example.com");

        assertEquals("PAID", confirmed.status());
    }

    @Test
    void doesNotAllowAnotherCustomerToReuseOrderPayment() {
        Payment existing = new Payment(
                42L, "owner@example.com", new BigDecimal("1250.00"), "VIETQR_TRANSFER");
        when(repository.findByOrderId(42L)).thenReturn(Optional.of(existing));

        assertThrows(ResponseStatusException.class,
                () -> service.charge(new ChargeRequest(
                        42L, new BigDecimal("1250.00"), "VIETQR_TRANSFER"), "other@example.com"));
    }
}
