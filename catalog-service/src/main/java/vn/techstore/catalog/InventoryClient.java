package vn.techstore.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Component
public class InventoryClient {
    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final RestClient restClient;
    private final String inventoryUrl;
    private final String serviceToken;

    public InventoryClient(RestClient.Builder restClientBuilder,
                           @Value("${services.inventory.url}") String inventoryUrl,
                           @Value("${app.internal.token}") String serviceToken) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = restClientBuilder.requestFactory(requestFactory).build();
        this.inventoryUrl = inventoryUrl;
        this.serviceToken = serviceToken;
    }

    public Map<Long, Integer> getStocks(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        List<InventoryResponse> response = execute(() -> restClient.post()
                .uri(inventoryUrl + "/internal/inventory/stocks")
                .header("X-Internal-Token", serviceToken)
                .body(new ProductIdsRequest(productIds))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                }));
        if (response == null) {
            throw unavailable(null);
        }
        Map<Long, Integer> stockByProduct = new HashMap<>();
        for (InventoryResponse item : response) {
            stockByProduct.put(item.productId(), item.stock());
        }
        for (Long productId : productIds) {
            if (!stockByProduct.containsKey(productId)) {
                log.warn("Missing inventory record for product {}, defaulting stock to 0.", productId);
                stockByProduct.put(productId, 0);
            }
        }
        return stockByProduct;
    }

    public int getStock(long productId) {
        Integer stock = getStocks(List.of(productId)).get(productId);
        if (stock == null) {
            throw unavailable(null);
        }
        return stock;
    }

    public void initialize(long productId, int stock) {
        for (int attempt = 1; attempt <= 30; attempt++) {
            try {
                restClient.put()
                        .uri(inventoryUrl + "/internal/inventory/{productId}/initialize", productId)
                        .header("X-Internal-Token", serviceToken)
                        .body(new QuantityRequest(stock))
                        .retrieve()
                        .toBodilessEntity();
                return;
            } catch (RestClientResponseException exception) {
                throw unavailable(exception);
            } catch (RestClientException exception) {
                if (attempt == 30) {
                    throw unavailable(exception);
                }
                try {
                    Thread.sleep(1_000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while waiting for the inventory service.", interrupted);
                }
            }
        }
    }

    public void setStock(long productId, int stock) {
        execute(() -> restClient.put()
                .uri(inventoryUrl + "/internal/inventory/{productId}", productId)
                .header("X-Internal-Token", serviceToken)
                .body(new QuantityRequest(stock))
                .retrieve()
                .toBodilessEntity());
    }

    public void delete(long productId) {
        execute(() -> restClient.delete()
                .uri(inventoryUrl + "/internal/inventory/{productId}", productId)
                .header("X-Internal-Token", serviceToken)
                .retrieve()
                .toBodilessEntity());
    }

    private <T> T execute(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException exception) {
            throw unavailable(exception);
        }
    }

    private ResponseStatusException unavailable(Throwable cause) {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "The inventory service is unavailable or returned incomplete stock data.", cause);
    }

    private record InventoryResponse(long productId, int stock) {
    }

    private record ProductIdsRequest(List<Long> productIds) {
    }

    private record QuantityRequest(int quantity) {
    }
}
