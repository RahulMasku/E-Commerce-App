package com.ecommerce.order.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    private UUID id;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(name = "subtotal_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotalAmount;

    @Column(name = "delivery_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal deliveryFee;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "delivery_method_code", nullable = false, length = 40)
    private String deliveryMethodCode;

    @Column(name = "delivery_quote_id")
    private UUID deliveryQuoteId;

    @Column(name = "shipping_address_snapshot", nullable = false, columnDefinition = "TEXT")
    private String shippingAddressSnapshot;

    @Column(name = "payment_expires_at", nullable = false)
    private Instant paymentExpiresAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Order() {
    }

    public Order(
            UUID id, String orderNumber, UUID customerId, String idempotencyKey, String requestHash,
            OrderStatus status, BigDecimal subtotalAmount, BigDecimal deliveryFee, BigDecimal totalAmount,
            String currency, String deliveryMethodCode, UUID deliveryQuoteId,
            String shippingAddressSnapshot, Instant paymentExpiresAt) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.status = status;
        this.subtotalAmount = subtotalAmount;
        this.deliveryFee = deliveryFee;
        this.totalAmount = totalAmount;
        this.currency = currency;
        this.deliveryMethodCode = deliveryMethodCode;
        this.deliveryQuoteId = deliveryQuoteId;
        this.shippingAddressSnapshot = shippingAddressSnapshot;
        this.paymentExpiresAt = paymentExpiresAt;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void addItem(OrderItem item) {
        items.add(item);
    }

    public UUID getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public UUID getCustomerId() { return customerId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getCurrency() { return currency; }
    public String getDeliveryMethodCode() { return deliveryMethodCode; }
    public UUID getDeliveryQuoteId() { return deliveryQuoteId; }
    public String getShippingAddressSnapshot() { return shippingAddressSnapshot; }
    public Instant getPaymentExpiresAt() { return paymentExpiresAt; }
    public List<OrderItem> getItems() { return items; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
