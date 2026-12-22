package vn.techstore.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@RestController
@RequestMapping("/internal/inventory")
public class InventoryController {
    private final InventoryService inventory;
    private final byte[] serviceToken;

    public InventoryController(InventoryService inventory, @Value("${app.internal.token}") String serviceToken) {
        if (serviceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("INTERNAL_SERVICE_TOKEN must contain at least 32 UTF-8 bytes.");
        }
        this.inventory = inventory;
        this.serviceToken = serviceToken.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/{productId}")
    public InventoryResponse get(@PathVariable long productId,
                                 @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        return inventory.get(productId);
    }

    @PostMapping("/stocks")
    public List<InventoryResponse> getAll(@Valid @RequestBody ProductIdsRequest request,
                                          @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        return inventory.getAll(request.productIds());
    }

    @PutMapping("/{productId}/initialize")
    public InventoryResponse initialize(@PathVariable long productId, @Valid @RequestBody QuantityRequest request,
                                        @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        return inventory.initialize(productId, request.quantity());
    }

    @PutMapping("/{productId}")
    public InventoryResponse setStock(@PathVariable long productId, @Valid @RequestBody QuantityRequest request,
                                      @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        return inventory.setStock(productId, request.quantity());
    }

    @PostMapping("/{productId}/reserve")
    public InventoryResponse reserve(@PathVariable long productId, @Valid @RequestBody ReservationRequest request,
                                     @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        return inventory.reserve(productId, request.quantity());
    }

    @PostMapping("/{productId}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable long productId, @Valid @RequestBody ReservationRequest request,
                        @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        inventory.release(productId, request.quantity());
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long productId,
                       @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        authorize(token);
        inventory.delete(productId);
    }

    private void authorize(String token) {
        if (token == null || !MessageDigest.isEqual(serviceToken, token.getBytes(StandardCharsets.UTF_8))) {
            throw new AccessDeniedException("A valid internal service token is required.");
        }
    }

    public record QuantityRequest(@Min(0) @Max(1_000_000) int quantity) {
    }

    public record ReservationRequest(@Positive @Max(100) int quantity) {
    }

    public record ProductIdsRequest(@NotEmpty @Size(max = 500) List<@Positive Long> productIds) {
    }
}
