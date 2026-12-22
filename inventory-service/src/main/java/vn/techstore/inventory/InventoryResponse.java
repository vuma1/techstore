package vn.techstore.inventory;

public record InventoryResponse(long productId, int stock) {
    static InventoryResponse from(InventoryItem item) {
        return new InventoryResponse(item.getProductId(), item.getStock());
    }
}
