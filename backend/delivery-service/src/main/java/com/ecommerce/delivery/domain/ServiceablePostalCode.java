package com.ecommerce.delivery.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "serviceable_postal_codes")
public class ServiceablePostalCode {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id", nullable = false)
    private DeliveryZone zone;

    @Column(name = "postal_code", nullable = false, length = 20)
    private String postalCode;

    @Column(nullable = false, length = 10)
    private String country;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ServiceablePostalCode() {
    }

    public ServiceablePostalCode(UUID id, DeliveryZone zone, String postalCode, String country, boolean active) {
        this.id = id;
        this.zone = zone;
        this.postalCode = postalCode;
        this.country = country;
        this.active = active;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public DeliveryZone getZone() { return zone; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
