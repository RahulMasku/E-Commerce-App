package com.ecommerce.delivery.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_fee_rules")
public class DeliveryFeeRule {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id", nullable = false)
    private DeliveryZone zone;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "method_id", nullable = false)
    private DeliveryMethod method;

    @Column(name = "base_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseFee;

    @Column(name = "free_delivery_threshold", precision = 12, scale = 2)
    private BigDecimal freeDeliveryThreshold;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DeliveryFeeRule() {
    }

    public DeliveryFeeRule(
            UUID id, DeliveryZone zone, DeliveryMethod method,
            BigDecimal baseFee, BigDecimal freeDeliveryThreshold, boolean active) {
        this.id = id;
        this.zone = zone;
        this.method = method;
        this.baseFee = baseFee;
        this.freeDeliveryThreshold = freeDeliveryThreshold;
        this.active = active;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public BigDecimal calculateFee(BigDecimal orderSubtotal) {
        if (freeDeliveryThreshold != null && orderSubtotal.compareTo(freeDeliveryThreshold) >= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return baseFee;
    }

    public UUID getId() { return id; }
    public DeliveryZone getZone() { return zone; }
    public DeliveryMethod getMethod() { return method; }
    public BigDecimal getBaseFee() { return baseFee; }
    public void setBaseFee(BigDecimal baseFee) { this.baseFee = baseFee; }
    public BigDecimal getFreeDeliveryThreshold() { return freeDeliveryThreshold; }
    public void setFreeDeliveryThreshold(BigDecimal freeDeliveryThreshold) { this.freeDeliveryThreshold = freeDeliveryThreshold; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
