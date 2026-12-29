package com.ecommerce.delivery.api;

import com.ecommerce.delivery.api.dto.*;
import com.ecommerce.delivery.application.DeliveryService;
import com.ecommerce.delivery.common.api.ApiResponse;
import com.ecommerce.delivery.domain.DeliveryFeeRule;
import com.ecommerce.delivery.domain.DeliveryMethod;
import com.ecommerce.delivery.domain.DeliveryZone;
import com.ecommerce.delivery.domain.ServiceablePostalCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/delivery")
@Validated
@Tag(name = "Delivery", description = "Delivery serviceability, fee quotes, and zone/method rules")
public class DeliveryController {

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @GetMapping("/serviceability")
    @Operation(summary = "Check delivery serviceability and available methods for a postal code")
    public ApiResponse<ServiceabilityResponse> checkServiceability(
            @RequestParam @NotBlank String postalCode,
            @RequestParam(defaultValue = "IN") String country) {
        return ApiResponse.ok(deliveryService.checkServiceability(postalCode, country));
    }

    @PostMapping("/quote")
    @Operation(summary = "Calculate delivery fee, window, and generate a delivery quote")
    public ApiResponse<DeliveryQuoteResponse> generateQuote(
            @Valid @RequestBody DeliveryQuoteRequest request) {
        return ApiResponse.ok(deliveryService.generateQuote(request));
    }

    // === Admin Endpoints ===

    @GetMapping("/zones")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List all delivery zones (ADMIN only)")
    public ApiResponse<List<DeliveryZone>> listZones() {
        return ApiResponse.ok(deliveryService.listZones());
    }

    @PostMapping("/zones")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a delivery zone (ADMIN only)")
    public ResponseEntity<ApiResponse<DeliveryZone>> createZone(@Valid @RequestBody DeliveryZoneRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(deliveryService.createZone(request), "Zone created"));
    }

    @PutMapping("/zones/{zoneId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update a delivery zone (ADMIN only)")
    public ApiResponse<DeliveryZone> updateZone(
            @PathVariable UUID zoneId,
            @Valid @RequestBody DeliveryZoneRequest request) {
        return ApiResponse.ok(deliveryService.updateZone(zoneId, request), "Zone updated");
    }

    @GetMapping("/postal-codes")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List serviceable postal codes for a zone (ADMIN only)")
    public ApiResponse<List<ServiceablePostalCode>> listPostalCodes(@RequestParam UUID zoneId) {
        return ApiResponse.ok(deliveryService.listPostalCodesByZone(zoneId));
    }

    @PostMapping("/postal-codes")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add a serviceable postal code (ADMIN only)")
    public ResponseEntity<ApiResponse<ServiceablePostalCode>> addPostalCode(
            @Valid @RequestBody PostalCodeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(deliveryService.addPostalCode(request), "Postal code added"));
    }

    @DeleteMapping("/postal-codes/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Delete a serviceable postal code (ADMIN only)")
    public ApiResponse<Void> deletePostalCode(@PathVariable UUID id) {
        deliveryService.deletePostalCode(id);
        return ApiResponse.ok(null, "Postal code deleted");
    }

    @GetMapping("/methods")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List delivery methods (ADMIN only)")
    public ApiResponse<List<DeliveryMethod>> listMethods() {
        return ApiResponse.ok(deliveryService.listMethods());
    }

    @PostMapping("/methods")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a delivery method (ADMIN only)")
    public ResponseEntity<ApiResponse<DeliveryMethod>> createMethod(
            @Valid @RequestBody DeliveryMethodRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(deliveryService.createMethod(request), "Method created"));
    }

    @PutMapping("/methods/{methodId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update a delivery method (ADMIN only)")
    public ApiResponse<DeliveryMethod> updateMethod(
            @PathVariable UUID methodId,
            @Valid @RequestBody DeliveryMethodRequest request) {
        return ApiResponse.ok(deliveryService.updateMethod(methodId, request), "Method updated");
    }

    @GetMapping("/fee-rules")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List delivery fee rules (ADMIN only)")
    public ApiResponse<List<DeliveryFeeRule>> listFeeRules() {
        return ApiResponse.ok(deliveryService.listFeeRules());
    }

    @PostMapping("/fee-rules")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a delivery fee rule (ADMIN only)")
    public ResponseEntity<ApiResponse<DeliveryFeeRule>> createFeeRule(
            @Valid @RequestBody DeliveryFeeRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(deliveryService.createFeeRule(request), "Fee rule created"));
    }

    @PutMapping("/fee-rules/{ruleId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update a delivery fee rule (ADMIN only)")
    public ApiResponse<DeliveryFeeRule> updateFeeRule(
            @PathVariable UUID ruleId,
            @Valid @RequestBody DeliveryFeeRuleRequest request) {
        return ApiResponse.ok(deliveryService.updateFeeRule(ruleId, request), "Fee rule updated");
    }
}
