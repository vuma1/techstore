package vn.techstore.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findBySlug(String slug);

    boolean existsByCategoryIgnoreCase(String category);

    @Query("""
            select p from Product p
            where (:category is null or lower(p.category) = lower(:category))
              and (:query is null or lower(p.name) like lower(concat('%', :query, '%'))
                   or lower(p.description) like lower(concat('%', :query, '%')))
            order by p.id
            """)
    List<Product> search(@Param("category") String category, @Param("query") String query);

}
