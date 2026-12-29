package com.ecommerce.notification.api.dto;

import com.ecommerce.notification.domain.NotificationStatus;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID customerId,
        String recipientEmail,
        String eventType,
        String referenceId,
        String subject,
        String htmlBody,
        NotificationStatus status,
        boolean isRead,
        Instant createdAt
) {
}
