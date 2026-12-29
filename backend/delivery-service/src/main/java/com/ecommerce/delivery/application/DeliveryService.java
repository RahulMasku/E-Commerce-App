package com.ecommerce.delivery.application;

import com.ecommerce.delivery.api.dto.*;
import com.ecommerce.delivery.common.exception.BusinessException;
import com.ecommerce.delivery.common.exception.ResourceNotFoundException;
import com.ecommerce.delivery.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DeliveryService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryService.class);

    private final DeliveryZoneRepository zoneRepository;
    private final ServiceablePostalCodeRepository postalCodeRepository;
    private final DeliveryMethodRepository methodRepository;
    private final DeliveryFeeRuleRepository feeRuleRepository;
    private final DeliveryQuoteRepository quoteRepository;
    private final long quoteTtlSeconds;

    public DeliveryService(
            DeliveryZoneRepository zoneRepository,
            ServiceablePostalCodeRepository postalCodeRepository,
            DeliveryMethodRepository methodRepository,
            DeliveryFeeRuleRepository feeRuleRepository,
            DeliveryQuoteRepository quoteRepository,
            @Value("${app.delivery.quote-ttl-seconds:900}") long quoteTtlSeconds) {
        this.zoneRepository = zoneRepository;
        this.postalCodeRepository = postalCodeRepository;
        this.methodRepository = methodRepository;
        this.feeRuleRepository = feeRuleRepository;
        this.quoteRepository = quoteRepository;
        this.quoteTtlSeconds = quoteTtlSeconds;
    }

    @Transactional(readOnly = true)
    public ServiceabilityResponse checkServiceability(String postalCode, String country) {
        String pc = postalCode.trim();
        String ctry = country.trim().toUpperCase();

        Optional<ServiceablePostalCode> match = postalCodeRepository
                .findByCountryIgnoreCaseAndPostalCodeIgnoreCaseAndActiveTrue(ctry, pc);
        if (match.isEmpty() || !match.get().getZone().isActive()) {
            return new ServiceabilityResponse(false, pc, ctry, null, List.of());
        }

        DeliveryZone zone = match.get().getZone();
        List<ServiceabilityResponse.AvailableMethodDto> methods = feeRuleRepository
                .findAllByZoneIdAndActiveTrue(zone.getId())
                .stream()
                .map(DeliveryFeeRule::getMethod)
                .filter(DeliveryMethod::isActive)
                .map(m -> new ServiceabilityResponse.AvailableMethodDto(
                        m.getCode(), m.getDisplayName(), m.getEstimatedMinDays(), m.getEstimatedMaxDays()))
                .toList();

        boolean serviceable = !methods.isEmpty();
        return new ServiceabilityResponse(serviceable, pc, ctry, zone.getCode(), methods);
    }

    @Transactional
    public DeliveryQuoteResponse generateQuote(DeliveryQuoteRequest request) {
        String pc = request.postalCode().trim();
        String ctry = request.country().trim().toUpperCase();
        String methodCode = request.deliveryMethodCode().trim().toUpperCase();
        Instant expiresAt = Instant.now().plusSeconds(Math.max(60, quoteTtlSeconds));

        Optional<ServiceablePostalCode> pcMatch = postalCodeRepository
                .findByCountryIgnoreCaseAndPostalCodeIgnoreCaseAndActiveTrue(ctry, pc);
        if (pcMatch.isEmpty() || !pcMatch.get().getZone().isActive()) {
            DeliveryQuote unserviceable = quoteRepository.save(new DeliveryQuote(
                    UUID.randomUUID(), pc, ctry, methodCode, request.orderSubtotal(),
                    null, null, null, false, expiresAt));
            return new DeliveryQuoteResponse(
                    unserviceable.getId(), false, pc, ctry, methodCode, null, null, null, null, expiresAt);
        }

        DeliveryZone zone = pcMatch.get().getZone();
        DeliveryMethod method = methodRepository.findByCodeIgnoreCase(methodCode)
                .filter(DeliveryMethod::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery method not found or inactive: " + methodCode));

        DeliveryFeeRule rule = feeRuleRepository.findByZoneIdAndMethodIdAndActiveTrue(zone.getId(), method.getId())
                .orElse(null);

        if (rule == null) {
            DeliveryQuote unserviceable = quoteRepository.save(new DeliveryQuote(
                    UUID.randomUUID(), pc, ctry, method.getCode(), request.orderSubtotal(),
                    null, null, null, false, expiresAt));
            return new DeliveryQuoteResponse(
                    unserviceable.getId(), false, pc, ctry, method.getCode(), method.getDisplayName(),
                    null, null, null, expiresAt);
        }

        BigDecimal fee = rule.calculateFee(request.orderSubtotal());
        DeliveryQuote quote = quoteRepository.save(new DeliveryQuote(
                UUID.randomUUID(),
                pc,
                ctry,
                method.getCode(),
                request.orderSubtotal(),
                fee,
                method.getEstimatedMinDays(),
                method.getEstimatedMaxDays(),
                true,
                expiresAt
        ));

        log.info("Generated delivery quoteId={} postalCode={} method={} fee={}",
                quote.getId(), pc, method.getCode(), fee);

        return new DeliveryQuoteResponse(
                quote.getId(),
                true,
                pc,
                ctry,
                method.getCode(),
                method.getDisplayName(),
                fee,
                method.getEstimatedMinDays(),
                method.getEstimatedMaxDays(),
                expiresAt
        );
    }

    // === Admin Management ===

    @Transactional(readOnly = true)
    public List<DeliveryZone> listZones() {
        return zoneRepository.findAll();
    }

    @Transactional
    public DeliveryZone createZone(DeliveryZoneRequest request) {
        String code = request.code().trim().toUpperCase();
        if (zoneRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessException("Delivery zone code already exists", HttpStatus.CONFLICT);
        }
        return zoneRepository.save(new DeliveryZone(
                UUID.randomUUID(), request.name().trim(), code, request.country().trim().toUpperCase(), request.active()));
    }

    @Transactional
    public DeliveryZone updateZone(UUID zoneId, DeliveryZoneRequest request) {
        DeliveryZone zone = zoneRepository.findById(zoneId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery zone not found"));
        zone.setName(request.name().trim());
        zone.setCode(request.code().trim().toUpperCase());
        zone.setCountry(request.country().trim().toUpperCase());
        zone.setActive(request.active());
        return zoneRepository.save(zone);
    }

    @Transactional
    public ServiceablePostalCode addPostalCode(PostalCodeRequest request) {
        DeliveryZone zone = zoneRepository.findById(request.zoneId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery zone not found"));
        String pc = request.postalCode().trim();
        String ctry = request.country().trim().toUpperCase();
        if (postalCodeRepository.existsByCountryIgnoreCaseAndPostalCodeIgnoreCase(ctry, pc)) {
            throw new BusinessException("Postal code already configured for country", HttpStatus.CONFLICT);
        }
        return postalCodeRepository.save(new ServiceablePostalCode(UUID.randomUUID(), zone, pc, ctry, request.active()));
    }

    @Transactional(readOnly = true)
    public List<ServiceablePostalCode> listPostalCodesByZone(UUID zoneId) {
        return postalCodeRepository.findAllByZoneId(zoneId);
    }

    @Transactional
    public void deletePostalCode(UUID id) {
        if (!postalCodeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Postal code entry not found");
        }
        postalCodeRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<DeliveryMethod> listMethods() {
        return methodRepository.findAll();
    }

    @Transactional
    public DeliveryMethod createMethod(DeliveryMethodRequest request) {
        String code = request.code().trim().toUpperCase();
        if (methodRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessException("Delivery method code already exists", HttpStatus.CONFLICT);
        }
        if (request.estimatedMaxDays() < request.estimatedMinDays()) {
            throw new BusinessException("estimatedMaxDays must be >= estimatedMinDays", HttpStatus.BAD_REQUEST);
        }
        return methodRepository.save(new DeliveryMethod(
                UUID.randomUUID(), code, request.displayName().trim(),
                request.estimatedMinDays(), request.estimatedMaxDays(), request.active()));
    }

    @Transactional
    public DeliveryMethod updateMethod(UUID methodId, DeliveryMethodRequest request) {
        DeliveryMethod method = methodRepository.findById(methodId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery method not found"));
        if (request.estimatedMaxDays() < request.estimatedMinDays()) {
            throw new BusinessException("estimatedMaxDays must be >= estimatedMinDays", HttpStatus.BAD_REQUEST);
        }
        method.setDisplayName(request.displayName().trim());
        method.setEstimatedMinDays(request.estimatedMinDays());
        method.setEstimatedMaxDays(request.estimatedMaxDays());
        method.setActive(request.active());
        return methodRepository.save(method);
    }

    @Transactional(readOnly = true)
    public List<DeliveryFeeRule> listFeeRules() {
        return feeRuleRepository.findAll();
    }

    @Transactional
    public DeliveryFeeRule createFeeRule(DeliveryFeeRuleRequest request) {
        DeliveryZone zone = zoneRepository.findById(request.zoneId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery zone not found"));
        DeliveryMethod method = methodRepository.findById(request.methodId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery method not found"));
        if (feeRuleRepository.existsByZoneIdAndMethodId(zone.getId(), method.getId())) {
            throw new BusinessException("Fee rule already exists for zone and method", HttpStatus.CONFLICT);
        }
        return feeRuleRepository.save(new DeliveryFeeRule(
                UUID.randomUUID(), zone, method, request.baseFee(),
                request.freeDeliveryThreshold(), request.active()));
    }

    @Transactional
    public DeliveryFeeRule updateFeeRule(UUID ruleId, DeliveryFeeRuleRequest request) {
        DeliveryFeeRule rule = feeRuleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Fee rule not found"));
        rule.setBaseFee(request.baseFee());
        rule.setFreeDeliveryThreshold(request.freeDeliveryThreshold());
        rule.setActive(request.active());
        return feeRuleRepository.save(rule);
    }
}
