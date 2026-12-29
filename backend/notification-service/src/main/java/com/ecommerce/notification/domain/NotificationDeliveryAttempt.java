package com.ecommerce.notification.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_delivery_attempts")
public class NotificationDeliveryAttempt {

    @Id
    private UUID id;

    @Column(name = "notification_id", nullable = false)
    private UUID notificationId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DeliveryAttemptStatus status;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    protected NotificationDeliveryAttempt() {
    }

    public NotificationDeliveryAttempt(
            UUID id, UUID notificationId, int attemptNumber,
            DeliveryAttemptStatus status, String errorMessage) {
        this.id = id;
        this.notificationId = notificationId;
        this.attemptNumber = attemptNumber;
        this.status = status;
        this.errorMessage = errorMessage;
        this.attemptedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getNotificationId() { return notificationId; }
    public int getAttemptNumber() { return attemptNumber; }
    public DeliveryAttemptStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getAttemptedAt() { return attemptedAt; }
}
