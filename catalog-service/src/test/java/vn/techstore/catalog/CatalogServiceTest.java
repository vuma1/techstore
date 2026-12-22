package vn.techstore.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogServiceTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final InventoryClient inventory = mock(InventoryClient.class);
    private final CatalogService service = new CatalogService(products, categories, inventory);

    @Test
    void searchFiltersByPriceAndStockAndSortsByPriceDesc() {
        Product p1 = product(1L, "phone-a", "Phone A", "Điện thoại", "15000000", 5);
        Product p2 = product(2L, "phone-b", "Phone B", "Điện thoại", "25000000", 0);
        Product p3 = product(3L, "phone-c", "Phone C", "Điện thoại", "20000000", 3);

        when(products.search("Điện thoại", null)).thenReturn(List.of(p1, p2, p3));
        when(inventory.getStocks(List.of(1L, 2L, 3L))).thenReturn(Map.of(1L, 5, 2L, 0, 3L, 3));

        var results = service.search("Điện thoại", null, "price_desc",
                new BigDecimal("10000000"), new BigDecimal("22000000"), true);

        assertEquals(2, results.size());
        assertEquals(3L, results.get(0).id());
        assertEquals(1L, results.get(1).id());
        assertEquals(3, results.get(0).stock());
    }

    private static Product product(long id, String slug, String name, String category, String price, int stock) {
        Product product = new Product(slug, name, category, "Desc", new BigDecimal(price), stock, null);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}
