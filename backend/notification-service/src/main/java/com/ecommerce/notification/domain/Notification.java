package com.ecommerce.notification.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(nullable = false, length = 255)
    private String subject;

    @Column(name = "html_body", nullable = false, columnDefinition = "TEXT")
    private String htmlBody;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationStatus status;

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Notification() {
    }

    public Notification(
            UUID id, UUID customerId, String recipientEmail, String eventType,
            String referenceId, String subject, String htmlBody, NotificationStatus status) {
        this.id = id;
        this.customerId = customerId;
        this.recipientEmail = recipientEmail;
        this.eventType = eventType;
        this.referenceId = referenceId;
        this.subject = subject;
        this.htmlBody = htmlBody;
        this.status = status;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getEventType() { return eventType; }
    public String getReferenceId() { return referenceId; }
    public String getSubject() { return subject; }
    public String getHtmlBody() { return htmlBody; }
    public NotificationStatus getStatus() { return status; }
    public void setStatus(NotificationStatus status) { this.status = status; }
    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
