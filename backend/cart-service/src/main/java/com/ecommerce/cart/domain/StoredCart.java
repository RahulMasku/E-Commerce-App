package com.ecommerce.cart.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class StoredCart {
    private UUID customerId;
    private Map<UUID, StoredCartItem> items = new LinkedHashMap<>();
    private Instant updatedAt;

    public StoredCart() {
    }

    public StoredCart(UUID customerId) {
        this.customerId = customerId;
        this.updatedAt = Instant.now();
    }

    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public Map<UUID, StoredCartItem> getItems() { return items; }
    public void setItems(Map<UUID, StoredCartItem> items) { this.items = items; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public static class StoredCartItem {
        private UUID productId;
        private String sku;
        private String productName;
        private BigDecimal unitPrice;
        private String currency;
        private String imageUrl;
        private int quantity;

        public StoredCartItem() {
        }

        public StoredCartItem(UUID productId, String sku, String productName, BigDecimal unitPrice,
                              String currency, String imageUrl, int quantity) {
            this.productId = productId;
            this.sku = sku;
            this.productName = productName;
            this.unitPrice = unitPrice;
            this.currency = currency;
            this.imageUrl = imageUrl;
            this.quantity = quantity;
        }

        public UUID getProductId() { return productId; }
        public void setProductId(UUID productId) { this.productId = productId; }
        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
        public String getCurrency() { return currency; }
        public void setCurrency(String currency) { this.currency = currency; }
        public String getImageUrl() { return imageUrl; }
        public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
    }
}
