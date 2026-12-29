package com.ecommerce.inventory;

import com.ecommerce.inventory.api.dto.CreateInventoryRequest;
import com.ecommerce.inventory.application.InventoryService;
import com.ecommerce.inventory.common.exception.BusinessException;
import com.ecommerce.inventory.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private StockReservationRepository reservationRepository;
    @Mock
    private InventoryAuditRepository auditRepository;
    @Mock
    private OutboxEventRepository outboxRepository;

    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(inventoryRepository, reservationRepository, auditRepository, outboxRepository);
    }

    @Test
    void createInventoryRejectsDuplicateProduct() {
        UUID pid = UUID.randomUUID();
        when(inventoryRepository.existsById(pid)).thenReturn(true);

        assertThatThrownBy(() -> service.createInventory(new CreateInventoryRequest(pid, 10, 2), "admin"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updateStockCannotGoBelowReservedQuantity() {
        UUID pid = UUID.randomUUID();
        Inventory inv = new Inventory(pid, 10, 2);
        inv.setReservedQuantity(6);
        when(inventoryRepository.findByIdForUpdate(pid)).thenReturn(Optional.of(inv));

        assertThatThrownBy(() -> service.updateStock(pid, 5, "correction", "admin"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void availableQuantityEqualsTotalMinusReserved() {
        Inventory inv = new Inventory(UUID.randomUUID(), 20, 5);
        inv.setReservedQuantity(7);
        assertThat(inv.getAvailableQuantity()).isEqualTo(13);
    }
}
