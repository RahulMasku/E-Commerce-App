package com.ecommerce.order.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_reservation_references")
public class OrderReservationReference {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "reservation_id", nullable = false)
    private UUID reservationId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReservationRefStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OrderReservationReference() {
    }

    public OrderReservationReference(UUID id, UUID orderId, UUID reservationId, Instant expiresAt, ReservationRefStatus status) {
        this.id = id;
        this.orderId = orderId;
        this.reservationId = reservationId;
        this.expiresAt = expiresAt;
        this.status = status;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public UUID getReservationId() { return reservationId; }
    public Instant getExpiresAt() { return expiresAt; }
    public ReservationRefStatus getStatus() { return status; }
    public void setStatus(ReservationRefStatus status) { this.status = status; }
}
