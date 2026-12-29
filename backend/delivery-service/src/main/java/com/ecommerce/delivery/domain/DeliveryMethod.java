package com.ecommerce.delivery.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_methods")
public class DeliveryMethod {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "estimated_min_days", nullable = false)
    private int estimatedMinDays;

    @Column(name = "estimated_max_days", nullable = false)
    private int estimatedMaxDays;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DeliveryMethod() {
    }

    public DeliveryMethod(UUID id, String code, String displayName, int estimatedMinDays, int estimatedMaxDays, boolean active) {
        this.id = id;
        this.code = code;
        this.displayName = displayName;
        this.estimatedMinDays = estimatedMinDays;
        this.estimatedMaxDays = estimatedMaxDays;
        this.active = active;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public int getEstimatedMinDays() { return estimatedMinDays; }
    public void setEstimatedMinDays(int estimatedMinDays) { this.estimatedMinDays = estimatedMinDays; }
    public int getEstimatedMaxDays() { return estimatedMaxDays; }
    public void setEstimatedMaxDays(int estimatedMaxDays) { this.estimatedMaxDays = estimatedMaxDays; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
