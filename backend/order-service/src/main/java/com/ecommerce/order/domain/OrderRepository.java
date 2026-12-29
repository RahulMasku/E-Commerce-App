package com.ecommerce.order.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    Optional<Order> findByOrderNumber(String orderNumber);
    Page<Order> findAllByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);
    List<Order> findAllByStatusAndPaymentExpiresAtBefore(OrderStatus status, Instant cutoff);
    List<Order> findAllByStatusAndCreatedAtBefore(OrderStatus status, Instant cutoff);
}
