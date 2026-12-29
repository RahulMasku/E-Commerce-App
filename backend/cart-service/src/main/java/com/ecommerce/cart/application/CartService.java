package com.ecommerce.cart.application;

import com.ecommerce.cart.api.dto.AddCartItemRequest;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.api.dto.UpdateCartItemRequest;
import com.ecommerce.cart.common.exception.ResourceNotFoundException;
import com.ecommerce.cart.domain.StoredCart;
import com.ecommerce.cart.domain.StoredCart.StoredCartItem;
import com.ecommerce.cart.infrastructure.ProductCatalogClient;
import com.ecommerce.cart.infrastructure.ProductCatalogClient.ProductSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class CartService {

    private static final Logger log = LoggerFactory.getLogger(CartService.class);
    private static final String KEY_PREFIX = "cart:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ProductCatalogClient catalogClient;
    private final long cartTtlSeconds;

    public CartService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            ProductCatalogClient catalogClient,
            @Value("${app.cart.ttl-seconds:604800}") long cartTtlSeconds) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.catalogClient = catalogClient;
        this.cartTtlSeconds = cartTtlSeconds;
    }

    public CartResponse getCart(UUID customerId) {
        StoredCart cart = loadCart(customerId);
        if (cart.getItems().isEmpty()) {
            return buildResponse(cart, Map.of());
        }

        List<UUID> productIds = new ArrayList<>(cart.getItems().keySet());
        Map<UUID, ProductSnapshot> liveProducts = catalogClient.getProductsBatch(productIds);
        if (!liveProducts.isEmpty()) {
            // Refresh authoritative prices/names in Redis
            for (StoredCartItem item : cart.getItems().values()) {
                ProductSnapshot live = liveProducts.get(item.getProductId());
                if (live != null && live.active()) {
                    item.setUnitPrice(live.price());
                    item.setProductName(live.name());
                    item.setSku(live.sku());
                    item.setCurrency(live.currency());
                    item.setImageUrl(live.imageUrl());
                }
            }
            saveCart(cart);
        }
        return buildResponse(cart, liveProducts);
    }

    public CartResponse addItem(UUID customerId, AddCartItemRequest request) {
        ProductSnapshot product = catalogClient.getActiveProduct(request.productId());
        StoredCart cart = loadCart(customerId);

        StoredCartItem existing = cart.getItems().get(product.id());
        int newQty = existing != null ? existing.getQuantity() + request.quantity() : request.quantity();
        cart.getItems().put(product.id(), new StoredCartItem(
                product.id(),
                product.sku(),
                product.name(),
                product.price(),
                product.currency(),
                product.imageUrl(),
                newQty
        ));
        cart.setUpdatedAt(Instant.now());
        saveCart(cart);

        log.info("Added productId={} qty={} to cart customerId={}", product.id(), request.quantity(), customerId);
        return cart.getItems().size() == 1
                ? buildResponse(cart, Map.of(product.id(), product))
                : getCart(customerId);
    }

    public CartResponse updateItemQuantity(UUID customerId, UUID productId, UpdateCartItemRequest request) {
        StoredCart cart = loadCart(customerId);
        if (!cart.getItems().containsKey(productId)) {
            throw new ResourceNotFoundException("Product not found in cart: " + productId);
        }
        ProductSnapshot product = catalogClient.getActiveProduct(productId);
        cart.getItems().put(productId, new StoredCartItem(
                product.id(),
                product.sku(),
                product.name(),
                product.price(),
                product.currency(),
                product.imageUrl(),
                request.quantity()
        ));
        cart.setUpdatedAt(Instant.now());
        saveCart(cart);
        return cart.getItems().size() == 1
                ? buildResponse(cart, Map.of(product.id(), product))
                : getCart(customerId);
    }

    public CartResponse removeItem(UUID customerId, UUID productId) {
        StoredCart cart = loadCart(customerId);
        if (cart.getItems().remove(productId) == null) {
            throw new ResourceNotFoundException("Product not found in cart: " + productId);
        }
        cart.setUpdatedAt(Instant.now());
        saveCart(cart);
        return cart.getItems().isEmpty()
                ? buildResponse(cart, Map.of())
                : getCart(customerId);
    }

    public void clearCart(UUID customerId) {
        redisTemplate.delete(KEY_PREFIX + customerId);
        log.info("Cleared cart customerId={}", customerId);
    }

    private StoredCart loadCart(UUID customerId) {
        String json = redisTemplate.opsForValue().get(KEY_PREFIX + customerId);
        if (json == null) {
            return new StoredCart(customerId);
        }
        try {
            return objectMapper.readValue(json, StoredCart.class);
        } catch (Exception ex) {
            return new StoredCart(customerId);
        }
    }

    private void saveCart(StoredCart cart) {
        try {
            String json = objectMapper.writeValueAsString(cart);
            redisTemplate.opsForValue().set(
                    KEY_PREFIX + cart.getCustomerId(),
                    json,
                    Duration.ofSeconds(Math.max(1, cartTtlSeconds))
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize cart", ex);
        }
    }

    private CartResponse buildResponse(StoredCart cart, Map<UUID, ProductSnapshot> liveProducts) {
        List<CartResponse.CartItemResponse> itemResponses = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQty = 0;
        boolean hasUnavailable = false;
        String currency = "INR";

        for (StoredCartItem item : cart.getItems().values()) {
            ProductSnapshot live = liveProducts.get(item.getProductId());
            boolean available = liveProducts.isEmpty() || (live != null && live.active());
            BigDecimal unitPrice = (live != null && live.active()) ? live.price() : item.getUnitPrice();
            BigDecimal lineTotal = available
                    ? unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()))
                    : BigDecimal.ZERO;

            if (available) {
                subtotal = subtotal.add(lineTotal);
                totalQty += item.getQuantity();
                currency = item.getCurrency();
            } else {
                hasUnavailable = true;
            }

            itemResponses.add(new CartResponse.CartItemResponse(
                    item.getProductId(),
                    item.getSku(),
                    item.getProductName(),
                    unitPrice,
                    item.getCurrency(),
                    item.getImageUrl(),
                    item.getQuantity(),
                    lineTotal,
                    available
            ));
        }

        return new CartResponse(
                cart.getCustomerId(),
                itemResponses,
                itemResponses.size(),
                totalQty,
                subtotal,
                currency,
                hasUnavailable,
                cart.getUpdatedAt()
        );
    }
}
