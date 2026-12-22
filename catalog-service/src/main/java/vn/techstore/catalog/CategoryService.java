package vn.techstore.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class CategoryService {
    private final CategoryRepository categories;
    private final ProductRepository products;

    public CategoryService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<String> list() {
        return categories.findAllByOrderByNameAsc().stream().map(Category::getName).toList();
    }

    public String create(String name) {
        String normalized = name.trim();
        if (categories.findByNameIgnoreCase(normalized).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This category already exists.");
        }
        return categories.save(new Category(normalized)).getName();
    }

    public void delete(String name) {
        Category category = categories.findByNameIgnoreCase(name)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        if (products.existsByCategoryIgnoreCase(category.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Move or remove this category's products before deleting it.");
        }
        categories.delete(category);
    }
}
