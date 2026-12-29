package com.ecommerce.order.domain;

public enum OrderStatus {
    PENDING_INVENTORY,
    PENDING_PAYMENT,
    OUT_OF_STOCK,
    CANCELLED,
    EXPIRED
}
