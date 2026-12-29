package com.ecommerce.inventory.api;

import com.ecommerce.inventory.api.dto.*;
import com.ecommerce.inventory.application.InventoryService;
import com.ecommerce.inventory.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Inventory", description = "Stock management, atomic reservations, and inventory audits")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create an inventory record (ADMIN only)")
    public ResponseEntity<ApiResponse<InventoryResponse>> createInventory(
            @Valid @RequestBody CreateInventoryRequest request,
            Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(inventoryService.createInventory(request, auth.getName()), "Inventory created"));
    }

    @GetMapping("/{productId}")
    @Operation(summary = "Get stock details for a product")
    public ResponseEntity<ApiResponse<InventoryResponse>> getInventory(@PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getInventory(productId)));
    }

    @GetMapping("/availability")
    @Operation(summary = "Check stock availability for multiple products")
    public ResponseEntity<ApiResponse<List<InventoryResponse>>> checkAvailability(
            @RequestParam List<UUID> productIds) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.checkAvailability(productIds)));
    }

    @PutMapping("/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update total stock quantity (ADMIN only)")
    public ResponseEntity<ApiResponse<InventoryResponse>> updateStock(
            @PathVariable UUID productId,
            @Valid @RequestBody StockAdjustmentRequest request,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryService.updateStock(productId, request.quantity(), request.reason(), auth.getName()),
                "Stock updated"));
    }

    @PostMapping("/{productId}/add")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add stock to a product (ADMIN only)")
    public ResponseEntity<ApiResponse<InventoryResponse>> addStock(
            @PathVariable UUID productId,
            @Valid @RequestBody StockAdjustmentRequest request,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryService.addStock(productId, request.quantity(), request.reason(), auth.getName()),
                "Stock added"));
    }

    @PostMapping("/{productId}/reduce")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Reduce available stock (ADMIN only)")
    public ResponseEntity<ApiResponse<InventoryResponse>> reduceStock(
            @PathVariable UUID productId,
            @Valid @RequestBody StockAdjustmentRequest request,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryService.reduceStock(productId, request.quantity(), request.reason(), auth.getName()),
                "Stock reduced"));
    }

    @GetMapping("/{productId}/audits")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get inventory audit history for a product (ADMIN only)")
    public ResponseEntity<ApiResponse<List<InventoryAuditResponse>>> getAuditHistory(@PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getAuditHistory(productId)));
    }

    @PostMapping("/reservations")
    @PreAuthorize("hasAnyRole('ADMIN','INTERNAL')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Atomically reserve stock for an order (Internal / ADMIN)")
    public ResponseEntity<ApiResponse<ReservationResponse>> reserveBatch(
            @Valid @RequestBody ReservationRequest request,
            Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(inventoryService.reserveBatch(request, auth.getName()), "Stock reserved"));
    }

    @PostMapping("/reservations/{id}/release")
    @PreAuthorize("hasAnyRole('ADMIN','INTERNAL')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Idempotently release reserved stock by reservation ID or order ID (Internal / ADMIN)")
    public ResponseEntity<ApiResponse<ReservationResponse>> releaseReservation(
            @PathVariable UUID id,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryService.releaseReservation(id, auth.getName()), "Reservation released"));
    }

    @PostMapping("/reservations/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN','INTERNAL')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Confirm and commit reserved stock (Internal / ADMIN)")
    public ResponseEntity<ApiResponse<ReservationResponse>> confirmReservation(
            @PathVariable UUID id,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(
                inventoryService.confirmReservation(id, auth.getName()), "Reservation confirmed"));
    }
}
