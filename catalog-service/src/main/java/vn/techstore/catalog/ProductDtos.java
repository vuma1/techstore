package vn.techstore.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ProductDtos {
    private ProductDtos() {
    }

    public record ProductRequest(
            @NotBlank @Size(max = 100) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Size(max = 60) String category,
            @NotBlank @Size(max = 2000) String description,
            @NotNull @DecimalMin(value = "0.01") BigDecimal price,
            @Min(0) @Max(1_000_000) int stock,
            @Size(max = 500) @Pattern(regexp = "https://.*", message = "Image URL must use HTTPS")
            String imageUrl) {
    }

    public record ProductResponse(Long id, String slug, String name, String category,
                                  String description, BigDecimal price, int stock, String imageUrl) {
        static ProductResponse from(Product product, int stock) {
            return new ProductResponse(product.getId(), product.getSlug(), product.getName(),
                    product.getCategory(), product.getDescription(), product.getPrice(),
                    stock, product.getImageUrl());
        }
    }
}
