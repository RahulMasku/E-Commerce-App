package com.ecommerce.delivery.domain;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeliveryFeeRuleRepository extends JpaRepository<DeliveryFeeRule, UUID> {
    @Override
    @EntityGraph(attributePaths = {"zone", "method"})
    List<DeliveryFeeRule> findAll();

    @EntityGraph(attributePaths = {"zone", "method"})
    List<DeliveryFeeRule> findAllByZoneIdAndActiveTrue(UUID zoneId);

    Optional<DeliveryFeeRule> findByZoneIdAndMethodIdAndActiveTrue(UUID zoneId, UUID methodId);
    boolean existsByZoneIdAndMethodId(UUID zoneId, UUID methodId);
}
