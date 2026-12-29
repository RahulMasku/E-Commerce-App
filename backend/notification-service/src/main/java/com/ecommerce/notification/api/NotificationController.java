package com.ecommerce.notification.api;

import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.application.NotificationService;
import com.ecommerce.notification.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Notifications", description = "Customer notification history and delivery management")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get authenticated customer's notification history")
    public ApiResponse<Page<NotificationResponse>> getMyNotifications(Authentication auth, Pageable pageable) {
        UUID customerId = UUID.fromString(auth.getName());
        return ApiResponse.ok(notificationService.getMyNotifications(customerId, pageable));
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a notification as read")
    public ApiResponse<NotificationResponse> markAsRead(
            @PathVariable UUID notificationId,
            Authentication auth) {
        UUID customerId = UUID.fromString(auth.getName());
        return ApiResponse.ok(notificationService.markAsRead(customerId, notificationId), "Marked as read");
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all notifications (ADMIN only)")
    public ApiResponse<Page<NotificationResponse>> listAll(Pageable pageable) {
        return ApiResponse.ok(notificationService.listAll(pageable));
    }

    @PostMapping("/{notificationId}/retry")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Retry a failed notification delivery (ADMIN only)")
    public ApiResponse<NotificationResponse> retryNotification(@PathVariable UUID notificationId) {
        return ApiResponse.ok(notificationService.retryNotification(notificationId), "Notification retried");
    }
}
