package com.ecommerce.order.api;

import com.ecommerce.order.api.dto.CancelOrderRequest;
import com.ecommerce.order.api.dto.CheckoutRequest;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.application.OrderService;
import com.ecommerce.order.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
@SecurityRequirement(name = "bearerAuth")
@Validated
@Tag(name = "Orders", description = "Checkout Saga orchestration, order history, and unpaid order cancellation")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/checkout")
    @Operation(summary = "Execute idempotent checkout Saga ending in PENDING_PAYMENT")
    public ResponseEntity<ApiResponse<OrderResponse>> checkout(
            Authentication auth,
            @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request) {
        UUID customerId = UUID.fromString(auth.getName());
        OrderResponse response = orderService.checkout(customerId, idempotencyKey.trim(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(response, "Order created in PENDING_PAYMENT state"));
    }

    @GetMapping
    @Operation(summary = "List customer's own orders (or all orders for ADMIN)")
    public ApiResponse<Page<OrderResponse>> listOrders(Authentication auth, Pageable pageable) {
        UUID requesterId = UUID.fromString(auth.getName());
        return ApiResponse.ok(orderService.listOrders(requesterId, isAdmin(auth), pageable));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Get order details and status history by ID")
    public ApiResponse<OrderResponse> getOrder(@PathVariable UUID orderId, Authentication auth) {
        UUID requesterId = UUID.fromString(auth.getName());
        return ApiResponse.ok(orderService.getOrder(orderId, requesterId, isAdmin(auth)));
    }

    @GetMapping("/number/{orderNumber}")
    @Operation(summary = "Get order details by order number")
    public ApiResponse<OrderResponse> getOrderByNumber(@PathVariable String orderNumber, Authentication auth) {
        UUID requesterId = UUID.fromString(auth.getName());
        return ApiResponse.ok(orderService.getOrderByNumber(orderNumber, requesterId, isAdmin(auth)));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Idempotently cancel an unpaid PENDING_PAYMENT order and release stock")
    public ApiResponse<OrderResponse> cancelOrder(
            @PathVariable UUID orderId,
            @jakarta.validation.Valid @RequestBody(required = false) CancelOrderRequest request,
            Authentication auth) {
        UUID requesterId = UUID.fromString(auth.getName());
        String reason = request != null ? request.reason() : null;
        return ApiResponse.ok(orderService.cancelOrder(orderId, requesterId, isAdmin(auth), reason), "Order cancelled");
    }

    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
