package com.ecommerce.order.api.dto;

import com.ecommerce.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID orderId,
        String orderNumber,
        UUID customerId,
        OrderStatus status,
        BigDecimal subtotalAmount,
        BigDecimal deliveryFee,
        BigDecimal totalAmount,
        String currency,
        String deliveryMethodCode,
        UUID deliveryQuoteId,
        Instant paymentExpiresAt,
        List<OrderItemResponse> items,
        List<OrderHistoryResponse> history,
        Instant createdAt,
        Instant updatedAt
) {
    public record OrderItemResponse(
            UUID productId,
            String sku,
            String productName,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal
    ) {
    }

    public record OrderHistoryResponse(
            OrderStatus fromStatus,
            OrderStatus toStatus,
            String reason,
            String changedBy,
            Instant createdAt
    ) {
    }
}
