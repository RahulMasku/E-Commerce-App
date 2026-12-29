package com.ecommerce.order.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrderReservationReferenceRepository extends JpaRepository<OrderReservationReference, UUID> {
    Optional<OrderReservationReference> findByOrderId(UUID orderId);
}
