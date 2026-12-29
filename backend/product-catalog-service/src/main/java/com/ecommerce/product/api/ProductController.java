package com.ecommerce.product.api;

import com.ecommerce.product.api.dto.*;
import com.ecommerce.product.application.ProductCatalogService;
import com.ecommerce.product.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products", description = "Product catalog search, details, and admin management")
public class ProductController {

    private final ProductCatalogService catalogService;

    public ProductController(ProductCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    @Operation(summary = "Search, filter, sort, and paginate products")
    public ResponseEntity<ApiResponse<Page<ProductResponse>>> searchProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false, defaultValue = "false") boolean includeInactive,
            Pageable pageable,
            Authentication authentication) {
        boolean allowInactive = includeInactive && isAdminOrInternal(authentication);
        return ResponseEntity.ok(ApiResponse.ok(
                catalogService.searchProducts(q, categoryId, brand, minPrice, maxPrice, allowInactive, pageable)));
    }

    @GetMapping("/{productId}")
    @Operation(summary = "Get product details by ID")
    public ResponseEntity<ApiResponse<ProductResponse>> getProduct(
            @PathVariable UUID productId,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok(
                catalogService.getProduct(productId, isAdminOrInternal(authentication))));
    }

    @PostMapping("/batch")
    @PreAuthorize("hasAnyRole('ADMIN','INTERNAL')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Batch lookup products by IDs (Internal / ADMIN)")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getProductsBatch(
            @Valid @RequestBody BatchProductRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(catalogService.getProductsBatch(request.productIds())));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a new product (ADMIN only)")
    public ResponseEntity<ApiResponse<ProductResponse>> createProduct(
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(catalogService.createProduct(request), "Product created"));
    }

    @PutMapping("/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update a product (ADMIN only)")
    public ResponseEntity<ApiResponse<ProductResponse>> updateProduct(
            @PathVariable UUID productId,
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                catalogService.updateProduct(productId, request), "Product updated"));
    }

    @PatchMapping("/{productId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Activate a product (ADMIN only)")
    public ResponseEntity<ApiResponse<ProductResponse>> activateProduct(@PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.ok(
                catalogService.setProductActive(productId, true), "Product activated"));
    }

    @PatchMapping("/{productId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Deactivate a product (ADMIN only)")
    public ResponseEntity<ApiResponse<ProductResponse>> deactivateProduct(@PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.ok(
                catalogService.setProductActive(productId, false), "Product deactivated"));
    }

    @DeleteMapping("/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Soft delete a product (ADMIN only)")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable UUID productId) {
        catalogService.softDeleteProduct(productId);
        return ResponseEntity.ok(ApiResponse.ok(null, "Product soft-deleted"));
    }

    @PostMapping("/{productId}/images")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add an image to a product (ADMIN only)")
    public ResponseEntity<ApiResponse<ProductImageResponse>> addProductImage(
            @PathVariable UUID productId,
            @Valid @RequestBody ProductImageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(catalogService.addProductImage(productId, request), "Product image added"));
    }

    @DeleteMapping("/{productId}/images/{imageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Delete a product image (ADMIN only)")
    public ResponseEntity<ApiResponse<Void>> deleteProductImage(
            @PathVariable UUID productId,
            @PathVariable UUID imageId) {
        catalogService.deleteProductImage(productId, imageId);
        return ResponseEntity.ok(ApiResponse.ok(null, "Product image deleted"));
    }

    private boolean isAdminOrInternal(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_INTERNAL".equals(a.getAuthority()));
    }
}
