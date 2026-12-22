package vn.techstore.order;

import vn.techstore.order.OrderDtos.OrderItemRequest;
import vn.techstore.order.OrderDtos.PlaceOrderRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OrderServiceTest {
    private OrderRepository repository;
    private MockRestServiceServer server;
    private OrderService service;

    @BeforeEach
    void setUp() {
        repository = mock(OrderRepository.class);
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = new OrderService(repository, builder.build(),
                "http://catalog", "http://inventory", "http://payment", "test-internal-token-at-least-32-chars");
    }

    @Test
    void calculatesStandardShippingBelowThresholdAndFreeAboveThreshold() {
        assertEquals(new BigDecimal("30000"), OrderService.calculateShippingFee(new BigDecimal("1999999")));
        assertEquals(BigDecimal.ZERO, OrderService.calculateShippingFee(new BigDecimal("2000000")));
    }

    @Test
    void placeOrderChargesSubtotalPlusShippingAndMarksPaid() {
        when(repository.save(any(CustomerOrder.class))).thenAnswer(inv -> {
            CustomerOrder order = inv.getArgument(0);
            if (order.getId() == null) {
                ReflectionTestUtils.setField(order, "id", 10L);
            }
            return order;
        });

        server.expect(requestTo("http://inventory/internal/inventory/1/reserve"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Token", "test-internal-token-at-least-32-chars"))
                .andRespond(withSuccess("{\"productId\":1,\"stock\":9}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://catalog/products/1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":1,\"slug\":\"mouse\",\"name\":\"Mouse\",\"category\":\"Phụ kiện\",\"description\":\"Good\",\"price\":500000,\"stock\":9}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://payment/payments/charge"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"id\":99,\"orderId\":10,\"amount\":530000,\"paymentMethod\":\"ONLINE_SIMULATED\",\"status\":\"SIMULATED\",\"createdAt\":\"2026-01-01T00:00:00Z\"}",
                        MediaType.APPLICATION_JSON));

        var request = new PlaceOrderRequest(
                List.of(new OrderItemRequest(1L, 1)),
                "Nguyen Van A", "0901234567", "123 Le Loi, Q1", "", "ONLINE_SIMULATED");
        var response = service.place(request, "buyer@example.com", "jwt-token");

        assertEquals("PAID", response.status());
        assertEquals(new BigDecimal("500000"), response.subtotal());
        assertEquals(new BigDecimal("30000"), response.shippingFee());
        assertEquals(new BigDecimal("530000"), response.total());
        server.verify();
    }

    @Test
    void placeOrderReleasesInventoryWhenPaymentFails() {
        when(repository.save(any(CustomerOrder.class))).thenAnswer(inv -> {
            CustomerOrder order = inv.getArgument(0);
            if (order.getId() == null) {
                ReflectionTestUtils.setField(order, "id", 11L);
            }
            return order;
        });

        server.expect(requestTo("http://inventory/internal/inventory/1/reserve"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"productId\":1,\"stock\":9}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://catalog/products/1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":1,\"slug\":\"phone\",\"name\":\"Phone\",\"category\":\"Điện thoại\",\"description\":\"Good\",\"price\":2500000,\"stock\":9}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://payment/payments/charge"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        server.expect(requestTo("http://inventory/internal/inventory/1/release"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        var request = new PlaceOrderRequest(
                List.of(new OrderItemRequest(1L, 1)),
                "Nguyen Van A", "0901234567", "123 Le Loi, Q1", "", "CASH_ON_DELIVERY");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.place(request, "buyer@example.com", "jwt-token"));
        assertEquals(502, ex.getStatusCode().value());
        server.verify();
    }

    @Test
    void cancelOrderReleasesInventoryAndMarksCancelled() {
        CustomerOrder order = new CustomerOrder(
                "buyer@example.com", "Nguyen Van A", "0901234567", "123 Le Loi", null,
                "CASH_ON_DELIVERY", new BigDecimal("2500000"), BigDecimal.ZERO, new BigDecimal("2500000"),
                List.of(new OrderLine(5L, "Headphones", new BigDecimal("2500000"), 1)));
        ReflectionTestUtils.setField(order, "id", 20L);
        order.markConfirmed(77L);

        when(repository.findById(20L)).thenReturn(Optional.of(order));
        when(repository.save(any(CustomerOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        server.expect(requestTo("http://inventory/internal/inventory/5/release"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        var result = service.cancel(20L, "buyer@example.com", false);

        assertEquals("CANCELLED", result.status());
        server.verify();
    }
}
