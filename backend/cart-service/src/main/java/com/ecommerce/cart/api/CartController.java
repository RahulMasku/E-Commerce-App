package com.ecommerce.cart.api;

import com.ecommerce.cart.api.dto.AddCartItemRequest;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.api.dto.UpdateCartItemRequest;
import com.ecommerce.cart.application.CartService;
import com.ecommerce.cart.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cart")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Cart", description = "Redis-backed shopping cart management")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(summary = "Retrieve authenticated customer's cart")
    public ApiResponse<CartResponse> getCart(Authentication auth) {
        return ApiResponse.ok(cartService.getCart(UUID.fromString(auth.getName())));
    }

    @PostMapping("/items")
    @Operation(summary = "Add a product to cart")
    public ApiResponse<CartResponse> addItem(
            Authentication auth,
            @Valid @RequestBody AddCartItemRequest request) {
        return ApiResponse.ok(cartService.addItem(UUID.fromString(auth.getName()), request), "Item added to cart");
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Update item quantity in cart")
    public ApiResponse<CartResponse> updateItem(
            Authentication auth,
            @PathVariable UUID productId,
            @Valid @RequestBody UpdateCartItemRequest request) {
        return ApiResponse.ok(
                cartService.updateItemQuantity(UUID.fromString(auth.getName()), productId, request),
                "Cart item updated");
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove item from cart")
    public ApiResponse<CartResponse> removeItem(
            Authentication auth,
            @PathVariable UUID productId) {
        return ApiResponse.ok(
                cartService.removeItem(UUID.fromString(auth.getName()), productId),
                "Cart item removed");
    }

    @DeleteMapping
    @Operation(summary = "Clear authenticated customer's cart")
    public ApiResponse<Void> clearCart(Authentication auth) {
        cartService.clearCart(UUID.fromString(auth.getName()));
        return ApiResponse.ok(null, "Cart cleared");
    }

    @GetMapping("/internal/{customerId}")
    @PreAuthorize("hasAnyRole('INTERNAL','ADMIN')")
    @Operation(summary = "Internal cart retrieval for Order Service")
    public ApiResponse<CartResponse> getCartInternal(@PathVariable UUID customerId) {
        return ApiResponse.ok(cartService.getCart(customerId));
    }

    @DeleteMapping("/internal/{customerId}")
    @PreAuthorize("hasAnyRole('INTERNAL','ADMIN')")
    @Operation(summary = "Internal cart clear for Order Service")
    public ApiResponse<Void> clearCartInternal(@PathVariable UUID customerId) {
        cartService.clearCart(customerId);
        return ApiResponse.ok(null, "Cart cleared");
    }
}
