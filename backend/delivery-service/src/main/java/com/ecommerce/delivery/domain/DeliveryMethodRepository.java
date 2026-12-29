package com.ecommerce.delivery.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DeliveryMethodRepository extends JpaRepository<DeliveryMethod, UUID> {
    Optional<DeliveryMethod> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
