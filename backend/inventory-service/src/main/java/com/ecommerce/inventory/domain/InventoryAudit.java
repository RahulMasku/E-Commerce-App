package com.ecommerce.inventory.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_audits")
public class InventoryAudit {

    @Id
    private UUID id;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;

    @Column(name = "total_after", nullable = false)
    private int totalAfter;

    @Column(name = "reserved_after", nullable = false)
    private int reservedAfter;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(length = 100)
    private String actor;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InventoryAudit() {
    }

    public InventoryAudit(
            UUID id, UUID productId, String action, int quantityDelta,
            int totalAfter, int reservedAfter, String referenceId, String actor) {
        this.id = id;
        this.productId = productId;
        this.action = action;
        this.quantityDelta = quantityDelta;
        this.totalAfter = totalAfter;
        this.reservedAfter = reservedAfter;
        this.referenceId = referenceId;
        this.actor = actor;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public String getAction() { return action; }
    public int getQuantityDelta() { return quantityDelta; }
    public int getTotalAfter() { return totalAfter; }
    public int getReservedAfter() { return reservedAfter; }
    public String getReferenceId() { return referenceId; }
    public String getActor() { return actor; }
    public Instant getCreatedAt() { return createdAt; }
}
