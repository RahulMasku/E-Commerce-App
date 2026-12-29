package com.ecommerce.order.application;

import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderRepository;
import com.ecommerce.order.domain.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class OrderExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryScheduler.class);

    private final OrderRepository orderRepository;
    private final OrderService orderService;

    public OrderExpiryScheduler(OrderRepository orderRepository, OrderService orderService) {
        this.orderRepository = orderRepository;
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "${app.order.expiry-poll-interval-ms:30000}")
    public void processExpiredOrders() {
        Instant now = Instant.now();
        List<Order> expired = orderRepository.findAllByStatusAndPaymentExpiresAtBefore(
                OrderStatus.PENDING_PAYMENT, now);

        for (Order order : expired) {
            try {
                orderService.expireOrder(order);
            } catch (Exception ex) {
                log.warn("Failed to expire orderId={}: {}", order.getId(), ex.getMessage());
            }
        }

        // Recover any orders stuck in PENDING_INVENTORY after a crash/restart
        List<Order> stuck = orderRepository.findAllByStatusAndCreatedAtBefore(
                OrderStatus.PENDING_INVENTORY, now.minusSeconds(120));
        for (Order order : stuck) {
            try {
                orderService.expireOrder(order);
            } catch (Exception ex) {
                log.warn("Failed to recover stuck PENDING_INVENTORY orderId={}: {}", order.getId(), ex.getMessage());
            }
        }
    }
}
