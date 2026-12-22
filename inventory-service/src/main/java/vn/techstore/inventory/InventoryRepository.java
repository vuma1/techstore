package vn.techstore.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<InventoryItem, Long> {
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InventoryItem i set i.stock = i.stock - :quantity "
            + "where i.productId = :productId and i.stock >= :quantity")
    int reserveStock(@Param("productId") long productId, @Param("quantity") int quantity);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InventoryItem i set i.stock = i.stock + :quantity where i.productId = :productId")
    int releaseStock(@Param("productId") long productId, @Param("quantity") int quantity);
}
