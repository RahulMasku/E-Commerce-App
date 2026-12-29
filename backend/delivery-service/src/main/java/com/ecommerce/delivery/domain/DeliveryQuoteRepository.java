package com.ecommerce.delivery.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DeliveryQuoteRepository extends JpaRepository<DeliveryQuote, UUID> {
}
