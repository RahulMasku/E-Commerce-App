package com.ecommerce.delivery.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_quotes")
public class DeliveryQuote {

    @Id
    private UUID id;

    @Column(name = "postal_code", nullable = false, length = 20)
    private String postalCode;

    @Column(nullable = false, length = 10)
    private String country;

    @Column(name = "delivery_method_code", length = 40)
    private String deliveryMethodCode;

    @Column(name = "order_subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal orderSubtotal;

    @Column(name = "delivery_fee", precision = 12, scale = 2)
    private BigDecimal deliveryFee;

    @Column(name = "estimated_min_days")
    private Integer estimatedMinDays;

    @Column(name = "estimated_max_days")
    private Integer estimatedMaxDays;

    @Column(nullable = false)
    private boolean serviceable;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DeliveryQuote() {
    }

    public DeliveryQuote(
            UUID id, String postalCode, String country, String deliveryMethodCode,
            BigDecimal orderSubtotal, BigDecimal deliveryFee,
            Integer estimatedMinDays, Integer estimatedMaxDays,
            boolean serviceable, Instant expiresAt) {
        this.id = id;
        this.postalCode = postalCode;
        this.country = country;
        this.deliveryMethodCode = deliveryMethodCode;
        this.orderSubtotal = orderSubtotal;
        this.deliveryFee = deliveryFee;
        this.estimatedMinDays = estimatedMinDays;
        this.estimatedMaxDays = estimatedMaxDays;
        this.serviceable = serviceable;
        this.expiresAt = expiresAt;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
    public String getDeliveryMethodCode() { return deliveryMethodCode; }
    public BigDecimal getOrderSubtotal() { return orderSubtotal; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public Integer getEstimatedMinDays() { return estimatedMinDays; }
    public Integer getEstimatedMaxDays() { return estimatedMaxDays; }
    public boolean isServiceable() { return serviceable; }
    public Instant getExpiresAt() { return expiresAt; }
}
