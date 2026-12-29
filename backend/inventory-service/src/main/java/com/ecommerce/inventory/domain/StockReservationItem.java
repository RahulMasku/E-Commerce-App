package com.ecommerce.inventory.domain;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "stock_reservation_items")
public class StockReservationItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private StockReservation reservation;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(nullable = false)
    private int quantity;

    protected StockReservationItem() {
    }

    public StockReservationItem(UUID id, StockReservation reservation, UUID productId, int quantity) {
        this.id = id;
        this.reservation = reservation;
        this.productId = productId;
        this.quantity = quantity;
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public int getQuantity() { return quantity; }
}
