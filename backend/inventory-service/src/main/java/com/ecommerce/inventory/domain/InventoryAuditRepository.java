package com.ecommerce.inventory.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InventoryAuditRepository extends JpaRepository<InventoryAudit, UUID> {
    List<InventoryAudit> findAllByProductIdOrderByCreatedAtDesc(UUID productId);
}
