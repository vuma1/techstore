package vn.techstore.catalog;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class CategorySeeder {
    @Bean
    CommandLineRunner seedCategories(CategoryRepository categories) {
        return args -> {
            for (String name : List.of("Điện thoại", "Laptop", "Máy tính bảng", "Màn hình", "Âm thanh", "Phụ kiện")) {
                if (categories.findByNameIgnoreCase(name).isEmpty()) {
                    categories.save(new Category(name));
                }
            }
        };
    }
}
