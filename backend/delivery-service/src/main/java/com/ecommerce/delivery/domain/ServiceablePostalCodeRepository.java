package com.ecommerce.delivery.domain;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceablePostalCodeRepository extends JpaRepository<ServiceablePostalCode, UUID> {
    Optional<ServiceablePostalCode> findByCountryIgnoreCaseAndPostalCodeIgnoreCaseAndActiveTrue(
            String country, String postalCode);
    boolean existsByCountryIgnoreCaseAndPostalCodeIgnoreCase(String country, String postalCode);

    @EntityGraph(attributePaths = "zone")
    List<ServiceablePostalCode> findAllByZoneId(UUID zoneId);
}
