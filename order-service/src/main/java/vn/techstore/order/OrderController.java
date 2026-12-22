package vn.techstore.order;

import vn.techstore.order.OrderDtos.OrderResponse;
import vn.techstore.order.OrderDtos.PlaceOrderRequest;
import vn.techstore.order.OrderDtos.UpdateOrderStatusRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
        boolean isAdmin = isAdmin(jwt);
        return orders.get(id, jwt.getSubject(), isAdmin);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return orders.cancel(id, jwt.getSubject(), isAdmin(jwt));
    }

    @PatchMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable long id,
                                      @Valid @RequestBody UpdateOrderStatusRequest request) {
        return orders.updateStatus(id, request.status());
    }

    @GetMapping
    public List<OrderResponse> all() {
        return orders.all();
    }

    private static boolean isAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("ADMIN");
    }
}
