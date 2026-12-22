package vn.techstore.inventory;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_items")
public class InventoryItem {
    @Id
    private Long productId;

    private int stock;

    protected InventoryItem() {
    }

    public InventoryItem(long productId, int stock) {
        this.productId = productId;
        this.stock = stock;
    }

    public Long getProductId() {
        return productId;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }
}
