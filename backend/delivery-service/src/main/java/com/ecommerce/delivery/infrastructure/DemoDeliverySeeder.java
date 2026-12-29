package com.ecommerce.delivery.infrastructure;

import com.ecommerce.delivery.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@Profile("local")
public class DemoDeliverySeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDeliverySeeder.class);

    private final DeliveryZoneRepository zoneRepository;
    private final ServiceablePostalCodeRepository postalCodeRepository;
    private final DeliveryMethodRepository methodRepository;
    private final DeliveryFeeRuleRepository feeRuleRepository;

    public DemoDeliverySeeder(
            DeliveryZoneRepository zoneRepository,
            ServiceablePostalCodeRepository postalCodeRepository,
            DeliveryMethodRepository methodRepository,
            DeliveryFeeRuleRepository feeRuleRepository) {
        this.zoneRepository = zoneRepository;
        this.postalCodeRepository = postalCodeRepository;
        this.methodRepository = methodRepository;
        this.feeRuleRepository = feeRuleRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (zoneRepository.count() > 0) {
            return;
        }
        DeliveryZone metro = zoneRepository.save(new DeliveryZone(
                UUID.randomUUID(), "Metro South", "METRO-SOUTH", "IN", true));
        postalCodeRepository.save(new ServiceablePostalCode(UUID.randomUUID(), metro, "560001", "IN", true));
        postalCodeRepository.save(new ServiceablePostalCode(UUID.randomUUID(), metro, "560103", "IN", true));

        DeliveryMethod standard = methodRepository.save(new DeliveryMethod(
                UUID.randomUUID(), "STANDARD", "Standard Delivery", 3, 5, true));
        DeliveryMethod express = methodRepository.save(new DeliveryMethod(
                UUID.randomUUID(), "EXPRESS", "Express Delivery", 1, 2, true));

        feeRuleRepository.save(new DeliveryFeeRule(
                UUID.randomUUID(), metro, standard, new BigDecimal("49.00"), new BigDecimal("999.00"), true));
        feeRuleRepository.save(new DeliveryFeeRule(
                UUID.randomUUID(), metro, express, new BigDecimal("149.00"), null, true));

        log.info("Seeded local demo delivery zones, postal codes, methods, and fee rules.");
    }
}
