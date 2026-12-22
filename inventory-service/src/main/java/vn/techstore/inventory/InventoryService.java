package vn.techstore.inventory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class InventoryService {
    private final InventoryRepository inventory;

    public InventoryService(InventoryRepository inventory) {
        this.inventory = inventory;
    }

    public InventoryResponse initialize(long productId, int stock) {
        InventoryItem item = inventory.findById(productId)
                .orElseGet(() -> inventory.save(new InventoryItem(productId, stock)));
        return InventoryResponse.from(item);
    }

    public InventoryResponse setStock(long productId, int stock) {
        InventoryItem item = inventory.findById(productId)
                .orElseGet(() -> new InventoryItem(productId, stock));
        item.setStock(stock);
        return InventoryResponse.from(inventory.save(item));
    }

    @Transactional(readOnly = true)
    public InventoryResponse get(long productId) {
        return inventory.findById(productId)
                .map(InventoryResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found."));
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getAll(List<Long> productIds) {
        return inventory.findAllById(productIds).stream()
                .map(InventoryResponse::from)
                .toList();
    }

    public InventoryResponse reserve(long productId, int quantity) {
        if (inventory.reserveStock(productId, quantity) == 0) {
            if (!inventory.existsById(productId)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found.");
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "There is not enough stock for this product.");
        }
        return get(productId);
    }

    public InventoryResponse release(long productId, int quantity) {
        if (inventory.releaseStock(productId, quantity) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item not found.");
        }
        return get(productId);
    }

    public void delete(long productId) {
        inventory.deleteById(productId);
    }
}
