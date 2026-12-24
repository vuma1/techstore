package vn.techstore.order;

import vn.techstore.order.OrderDtos.OrderResponse;
import vn.techstore.order.OrderDtos.PlaceOrderRequest;
import vn.techstore.order.OrderDtos.VietQrInfo;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@Valid @RequestBody PlaceOrderRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return orders.place(request, jwt.getSubject(), jwt.getTokenValue());
    }

    @GetMapping("/mine")
    public List<OrderResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return orders.mine(jwt.getSubject());
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.get(id, jwt.getSubject());
    }

    @GetMapping("/{id}/qr")
    public VietQrInfo qr(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.getPaymentQr(id, jwt.getSubject(), jwt.getTokenValue());
    }

    @PostMapping("/{id}/confirm-payment")
    public OrderResponse confirmPayment(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.confirmPayment(id, jwt.getSubject(), jwt.getTokenValue());
    }

    @PostMapping("/{id}/ship")
    public OrderResponse ship(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.startShipping(id, jwt.getSubject());
    }

    @PostMapping("/{id}/confirm-delivery")
    public OrderResponse confirmDelivery(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.confirmDelivery(id, jwt.getSubject(), jwt.getTokenValue());
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.cancel(id, jwt.getSubject(), jwt.getTokenValue());
    }
}
