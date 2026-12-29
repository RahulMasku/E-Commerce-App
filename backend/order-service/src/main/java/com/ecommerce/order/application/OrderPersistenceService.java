package com.ecommerce.order.application;

import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.common.exception.BusinessException;
import com.ecommerce.order.domain.*;
import com.ecommerce.order.infrastructure.ServiceClients;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderPersistenceService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderReservationReferenceRepository reservationRefRepository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public OrderPersistenceService(
            OrderRepository orderRepository,
            OrderStatusHistoryRepository historyRepository,
            OrderReservationReferenceRepository reservationRefRepository,
            OutboxEventRepository outboxRepository,
            ObjectMapper objectMapper) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.reservationRefRepository = reservationRefRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Order createPendingInventoryOrder(
            UUID customerId,
            String idempotencyKey,
            String requestHash,
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal total,
            String currency,
            String deliveryMethodCode,
            UUID deliveryQuoteId,
            String shippingAddressSnapshot,
            Instant paymentExpiresAt,
            List<PreparedItem> preparedItems) {
        String orderNumber = "ORD-" + Long.toString(Math.abs(UUID.randomUUID().getMostSignificantBits()), 36).toUpperCase();
        Order order = new Order(
                UUID.randomUUID(),
                orderNumber,
                customerId,
                idempotencyKey,
                requestHash,
                OrderStatus.PENDING_INVENTORY,
                subtotal,
                deliveryFee,
                total,
                currency,
                deliveryMethodCode,
                deliveryQuoteId,
                shippingAddressSnapshot,
                paymentExpiresAt
        );
        for (PreparedItem item : preparedItems) {
            order.addItem(new OrderItem(
                    UUID.randomUUID(),
                    order,
                    item.productId(),
                    item.sku(),
                    item.productName(),
                    item.unitPrice(),
                    item.quantity(),
                    item.lineTotal()
            ));
        }
        orderRepository.save(order);
        historyRepository.save(new OrderStatusHistory(
                UUID.randomUUID(), order.getId(), null, OrderStatus.PENDING_INVENTORY,
                "Checkout initiated", customerId.toString()));
        return order;
    }

    @Transactional
    public void markOutOfStock(UUID orderId, String reason, String actor) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        OrderStatus prev = order.getStatus();
        if (prev == OrderStatus.OUT_OF_STOCK) {
            return;
        }
        order.setStatus(OrderStatus.OUT_OF_STOCK);
        orderRepository.save(order);
        historyRepository.save(new OrderStatusHistory(
                UUID.randomUUID(), orderId, prev, OrderStatus.OUT_OF_STOCK, reason, actor));
    }

    @Transactional
    public Order completeCheckoutToPendingPayment(
            UUID orderId,
            ServiceClients.ReservationResult reservationResult,
            String actor) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        OrderStatus prev = order.getStatus();
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        orderRepository.save(order);

        reservationRefRepository.save(new OrderReservationReference(
                UUID.randomUUID(),
                orderId,
                reservationResult.reservationId(),
                reservationResult.expiresAt(),
                ReservationRefStatus.RESERVED
        ));

        historyRepository.save(new OrderStatusHistory(
                UUID.randomUUID(), orderId, prev, OrderStatus.PENDING_PAYMENT,
                "Inventory reserved", actor));

        List<Map<String, Object>> itemPayloads = order.getItems().stream()
                .map(i -> Map.<String, Object>of(
                        "productId", i.getProductId().toString(),
                        "sku", i.getSku(),
                        "productName", i.getProductName(),
                        "unitPrice", i.getUnitPrice(),
                        "quantity", i.getQuantity(),
                        "lineTotal", i.getLineTotal()))
                .toList();
        Map<String, Object> payloadMap = new LinkedHashMap<>();
        payloadMap.put("orderId", order.getId().toString());
        payloadMap.put("orderNumber", order.getOrderNumber());
        payloadMap.put("customerId", order.getCustomerId().toString());
        payloadMap.put("status", "PENDING_PAYMENT");
        payloadMap.put("subtotalAmount", order.getSubtotalAmount());
        payloadMap.put("deliveryFee", order.getDeliveryFee());
        payloadMap.put("totalAmount", order.getTotalAmount());
        payloadMap.put("currency", order.getCurrency());
        payloadMap.put("paymentExpiresAt", order.getPaymentExpiresAt().toString());
        payloadMap.put("items", itemPayloads);
        String payload = objectMapper.writeValueAsString(payloadMap);
        outboxRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                "Order",
                order.getId().toString(),
                "order.created",
                "order.created",
                payload
        ));
        return order;
    }

    @Transactional
    public Order transitionToReleasedTerminalState(
            UUID orderId,
            OrderStatus targetStatus,
            String reason,
            String actor,
            String eventType) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        if (order.getStatus() == targetStatus) {
            return order;
        }
        if (targetStatus == OrderStatus.CANCELLED && order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("Only PENDING_PAYMENT orders can be cancelled", HttpStatus.CONFLICT);
        }

        OrderStatus prev = order.getStatus();
        order.setStatus(targetStatus);
        orderRepository.save(order);

        reservationRefRepository.findByOrderId(orderId).ifPresent(ref -> {
            ref.setStatus(ReservationRefStatus.RELEASED);
            reservationRefRepository.save(ref);
        });

        historyRepository.save(new OrderStatusHistory(
                UUID.randomUUID(), orderId, prev, targetStatus, reason, actor));

        Map<String, Object> payloadMap = new LinkedHashMap<>();
        payloadMap.put("orderId", order.getId().toString());
        payloadMap.put("orderNumber", order.getOrderNumber());
        payloadMap.put("customerId", order.getCustomerId().toString());
        payloadMap.put("status", targetStatus.name());
        payloadMap.put("reason", reason != null ? reason : "");
        String payload = objectMapper.writeValueAsString(payloadMap);
        outboxRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                "Order",
                order.getId().toString(),
                eventType,
                eventType,
                payload
        ));
        return order;
    }

    @Transactional(readOnly = true)
    public OrderResponse toOrderResponse(Order o) {
        List<OrderResponse.OrderItemResponse> itemDtos = o.getItems().stream()
                .map(i -> new OrderResponse.OrderItemResponse(
                        i.getProductId(), i.getSku(), i.getProductName(),
                        i.getUnitPrice(), i.getQuantity(), i.getLineTotal()))
                .toList();
        List<OrderResponse.OrderHistoryResponse> historyDtos = historyRepository
                .findAllByOrderIdOrderByCreatedAtAsc(o.getId())
                .stream()
                .map(h -> new OrderResponse.OrderHistoryResponse(
                        h.getFromStatus(), h.getToStatus(), h.getReason(), h.getChangedBy(), h.getCreatedAt()))
                .toList();
        return new OrderResponse(
                o.getId(),
                o.getOrderNumber(),
                o.getCustomerId(),
                o.getStatus(),
                o.getSubtotalAmount(),
                o.getDeliveryFee(),
                o.getTotalAmount(),
                o.getCurrency(),
                o.getDeliveryMethodCode(),
                o.getDeliveryQuoteId(),
                o.getPaymentExpiresAt(),
                itemDtos,
                historyDtos,
                o.getCreatedAt(),
                o.getUpdatedAt()
        );
    }

    public record PreparedItem(
            UUID productId,
            String sku,
            String productName,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal
    ) {
    }
}
