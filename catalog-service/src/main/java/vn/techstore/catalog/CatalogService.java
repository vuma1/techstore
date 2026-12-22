package vn.techstore.catalog;

import vn.techstore.catalog.ProductDtos.ProductRequest;
import vn.techstore.catalog.ProductDtos.ProductResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Map;
import java.util.List;
import java.util.stream.Stream;

@Service
@Transactional
public class CatalogService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final InventoryClient inventory;

    public CatalogService(ProductRepository products, CategoryRepository categories, InventoryClient inventory) {
        this.products = products;
        this.categories = categories;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> search(String category, String query) {
        return search(category, query, null, null, null, false);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> search(String category, String query, String sort,
                                        BigDecimal minPrice, BigDecimal maxPrice, boolean inStockOnly) {
        List<Product> matches = products.search(blankToNull(category), blankToNull(query));
        Map<Long, Integer> stockByProduct = inventory.getStocks(matches.stream().map(Product::getId).toList());
        Stream<ProductResponse> stream = matches.stream()
                .map(product -> ProductResponse.from(product, stockByProduct.getOrDefault(product.getId(), 0)));
        if (minPrice != null) {
            stream = stream.filter(product -> product.price().compareTo(minPrice) >= 0);
        }
        if (maxPrice != null) {
            stream = stream.filter(product -> product.price().compareTo(maxPrice) <= 0);
        }
        if (inStockOnly) {
            stream = stream.filter(product -> product.stock() > 0);
        }
        if (sort != null && !sort.isBlank()) {
            stream = switch (sort.trim().toLowerCase()) {
                case "price_asc" -> stream.sorted(Comparator.comparing(ProductResponse::price)
                        .thenComparing(ProductResponse::id));
                case "price_desc" -> stream.sorted(Comparator.comparing(ProductResponse::price).reversed()
                        .thenComparing(ProductResponse::id));
                case "name_asc" -> stream.sorted(Comparator.comparing(ProductResponse::name,
                        String.CASE_INSENSITIVE_ORDER));
                case "newest" -> stream.sorted(Comparator.comparing(ProductResponse::id).reversed());
                default -> stream;
            };
        }
        return stream.toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        Product product = findProduct(id);
        return ProductResponse.from(product, inventory.getStock(id));
    }

    @Transactional(readOnly = true)
    public List<String> categories() {
        return categories.findAllByOrderByNameAsc().stream().map(Category::getName).toList();
    }

    public ProductResponse create(ProductRequest request) {
        if (products.findBySlug(request.slug()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A product with this slug already exists.");
        }
        Product product = new Product(request.slug(), request.name().trim(), requireCategory(request.category()),
                request.description().trim(), request.price(), request.stock(), request.imageUrl());
        Product saved = products.save(product);
        inventory.initialize(saved.getId(), request.stock());
        return ProductResponse.from(saved, request.stock());
    }

    public ProductResponse update(long id, ProductRequest request) {
        Product product = findProduct(id);
        products.findBySlug(request.slug()).filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "A product with this slug already exists.");
                });
        product.update(request.slug(), request.name().trim(), requireCategory(request.category()),
                request.description().trim(), request.price(), request.stock(), request.imageUrl());
        Product saved = products.save(product);
        inventory.setStock(id, request.stock());
        return ProductResponse.from(saved, request.stock());
    }

    public void delete(long id) {
        findProduct(id);
        inventory.delete(id);
        products.deleteById(id);
    }

    private Product findProduct(long id) {
        return products.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private String requireCategory(String name) {
        return categories.findByNameIgnoreCase(name.trim())
                .map(Category::getName)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Create this category before assigning it to a product."));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
