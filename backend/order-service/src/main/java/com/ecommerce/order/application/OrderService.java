package com.ecommerce.order.application;

import com.ecommerce.order.api.dto.CheckoutRequest;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.application.OrderPersistenceService.PreparedItem;
import com.ecommerce.order.common.exception.BusinessException;
import com.ecommerce.order.common.exception.ResourceNotFoundException;
import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderRepository;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.infrastructure.ServiceClients;
import com.ecommerce.order.infrastructure.ServiceClients.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OrderPersistenceService persistenceService;
    private final ServiceClients clients;
    private final long reservationTtlSeconds;

    public OrderService(
            OrderRepository orderRepository,
            OrderPersistenceService persistenceService,
            ServiceClients clients,
            @Value("${app.order.reservation-ttl-seconds:900}") long reservationTtlSeconds) {
        this.orderRepository = orderRepository;
        this.persistenceService = persistenceService;
        this.clients = clients;
        this.reservationTtlSeconds = reservationTtlSeconds;
    }

    /**
     * 14-step checkout Saga without holding a DB transaction open during network calls.
     */
    public OrderResponse checkout(UUID customerId, String idempotencyKey, CheckoutRequest request) {
        String requestHash = hashRequest(customerId, request);

        // Step 1: Idempotency check
        Optional<Order> existingOpt = orderRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            Order existing = existingOpt.get();
            if (!existing.getRequestHash().equals(requestHash)) {
                throw new BusinessException("Idempotency-Key reused with different checkout payload", HttpStatus.CONFLICT);
            }
            if (existing.getStatus() == OrderStatus.OUT_OF_STOCK) {
                throw new BusinessException("Insufficient stock for one or more items", HttpStatus.CONFLICT);
            }
            return persistenceService.toOrderResponse(existing);
        }

        // Step 2: Validate customer
        CustomerProfile customer = clients.getCustomer(customerId);
        if (!"ACTIVE".equalsIgnoreCase(customer.status())) {
            throw new BusinessException("Customer account is not active", HttpStatus.FORBIDDEN);
        }

        // Step 3: Retrieve & validate delivery address
        CustomerAddress address = clients.getCustomerAddress(customerId, request.addressId());

        // Step 4: Retrieve cart items
        List<CartItem> cartItems = clients.getCartItems(customerId);
        if (cartItems.isEmpty()) {
            throw new BusinessException("Cannot checkout with an empty cart", HttpStatus.BAD_REQUEST);
        }

        // Step 5: Retrieve authoritative product prices & validate active status
        List<UUID> productIds = cartItems.stream().map(CartItem::productId).distinct().toList();
        Map<UUID, ProductInfo> products = clients.getProductsBatch(productIds);

        List<PreparedItem> preparedItems = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        String currency = "INR";

        for (CartItem ci : cartItems) {
            ProductInfo p = products.get(ci.productId());
            if (p == null || !p.active()) {
                throw new BusinessException("Product is inactive or unavailable: " + ci.productId(), HttpStatus.CONFLICT);
            }
            BigDecimal lineTotal = p.price().multiply(BigDecimal.valueOf(ci.quantity()));
            subtotal = subtotal.add(lineTotal);
            currency = p.currency();
            preparedItems.add(new PreparedItem(p.id(), p.sku(), p.name(), p.price(), ci.quantity(), lineTotal));
        }

        // Step 6: Delivery serviceability & fee calculation
        DeliveryQuote quote = clients.getDeliveryQuote(
                address.postalCode(), address.country(), subtotal, request.deliveryMethodCode());
        if (!quote.serviceable()) {
            throw new BusinessException("Delivery is not available for postal code " + address.postalCode(), HttpStatus.UNPROCESSABLE_ENTITY);
        }
        BigDecimal deliveryFee = quote.deliveryFee();
        BigDecimal total = subtotal.add(deliveryFee);
        Instant paymentExpiresAt = Instant.now().plusSeconds(Math.max(60, reservationTtlSeconds));

        // Step 7: Create order in PENDING_INVENTORY (short ACID TX)
        Order order;
        try {
            order = persistenceService.createPendingInventoryOrder(
                    customerId, idempotencyKey, requestHash,
                    subtotal, deliveryFee, total, currency,
                    quote.methodCode(), quote.quoteId(), address.rawJson(),
                    paymentExpiresAt, preparedItems
            );
        } catch (DataIntegrityViolationException ex) {
            // Concurrent duplicate request race
            Order raced = orderRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> ex);
            if (!raced.getRequestHash().equals(requestHash)) {
                throw new BusinessException("Idempotency-Key reused with different checkout payload", HttpStatus.CONFLICT);
            }
            return persistenceService.toOrderResponse(raced);
        }

        // Step 8: Atomic inventory reservation (outside DB TX)
        ReservationResult reservationResult;
        try {
            reservationResult = clients.reserveInventory(order.getId(), paymentExpiresAt, cartItems);
        } catch (BusinessException ex) {
            // Step 9: Handle reservation failure cleanly
            persistenceService.markOutOfStock(order.getId(), ex.getMessage(), "inventory-service");
            throw ex;
        }

        // Steps 10-13: Store reservation reference, transition to PENDING_PAYMENT, save snapshots + outbox
        Order completed;
        try {
            completed = persistenceService.completeCheckoutToPendingPayment(
                    order.getId(), reservationResult, customerId.toString());
        } catch (Exception ex) {
            // Saga compensation: release reserved stock if local completion fails
            log.error("Checkout completion failed after inventory reservation for orderId={}; releasing stock", order.getId(), ex);
            try {
                clients.releaseInventory(order.getId());
            } catch (Exception releaseEx) {
                log.error("Failed compensating inventory release for orderId={}", order.getId(), releaseEx);
            }
            throw ex;
        }

        // Step 14: Clear cart best-effort
        clients.clearCartBestEffort(customerId);
        log.info("Checkout completed orderId={} orderNumber={} status=PENDING_PAYMENT",
                completed.getId(), completed.getOrderNumber());
        return persistenceService.toOrderResponse(completed);
    }

    public Page<OrderResponse> listOrders(UUID customerId, boolean isAdmin, Pageable pageable) {
        Page<Order> page = isAdmin
                ? orderRepository.findAll(pageable)
                : orderRepository.findAllByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
        return page.map(persistenceService::toOrderResponse);
    }

    public OrderResponse getOrder(UUID orderId, UUID requesterId, boolean isAdmin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        enforceOwnershipOrAdmin(order, requesterId, isAdmin);
        return persistenceService.toOrderResponse(order);
    }

    public OrderResponse getOrderByNumber(String orderNumber, UUID requesterId, boolean isAdmin) {
        Order order = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
        enforceOwnershipOrAdmin(order, requesterId, isAdmin);
        return persistenceService.toOrderResponse(order);
    }

    public OrderResponse cancelOrder(UUID orderId, UUID requesterId, boolean isAdmin, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        enforceOwnershipOrAdmin(order, requesterId, isAdmin);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            return persistenceService.toOrderResponse(order);
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("Only PENDING_PAYMENT orders can be cancelled", HttpStatus.CONFLICT);
        }

        clients.releaseInventory(orderId);
        String cancelReason = (reason != null && !reason.isBlank()) ? reason : "Cancelled by customer";
        Order cancelled = persistenceService.transitionToReleasedTerminalState(
                orderId, OrderStatus.CANCELLED, cancelReason, requesterId.toString(), "order.cancelled");
        return persistenceService.toOrderResponse(cancelled);
    }

    public void expireOrder(Order order) {
        if (order.getStatus() == OrderStatus.EXPIRED) {
            return;
        }
        clients.releaseInventory(order.getId());
        persistenceService.transitionToReleasedTerminalState(
                order.getId(), OrderStatus.EXPIRED, "Payment reservation expired", "order-expiry-scheduler", "order.expired");
        log.info("Expired unpaid orderId={} orderNumber={}", order.getId(), order.getOrderNumber());
    }

    private void enforceOwnershipOrAdmin(Order order, UUID requesterId, boolean isAdmin) {
        if (!isAdmin && !order.getCustomerId().equals(requesterId)) {
            throw new BusinessException("Access denied to order", HttpStatus.FORBIDDEN);
        }
    }

    private String hashRequest(UUID customerId, CheckoutRequest req) {
        try {
            String raw = customerId + ":" + req.addressId() + ":" + req.deliveryMethodCode().trim().toUpperCase();
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
