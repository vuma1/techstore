package vn.techstore.inventory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {
    @Mock
    private InventoryRepository inventory;

    @InjectMocks
    private InventoryService service;

    @Test
    void reserveDecreasesAvailableStock() {
        when(inventory.reserveStock(12, 3)).thenReturn(1);
        when(inventory.findById(12L)).thenReturn(Optional.of(new InventoryItem(12, 7)));

        InventoryResponse response = service.reserve(12, 3);

        assertEquals(7, response.stock());
    }

    @Test
    void reserveRejectsInsufficientStock() {
        when(inventory.reserveStock(12, 3)).thenReturn(0);
        when(inventory.existsById(12L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.reserve(12, 3));

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void initializeDoesNotOverwriteExistingInventory() {
        when(inventory.findById(12L)).thenReturn(Optional.of(new InventoryItem(12, 7)));

        InventoryResponse response = service.initialize(12, 99);

        assertEquals(7, response.stock());
        verify(inventory, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
