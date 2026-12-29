package com.ecommerce.notification.application;

import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.common.exception.ResourceNotFoundException;
import com.ecommerce.notification.domain.*;
import com.ecommerce.notification.infrastructure.CustomerClient;
import com.ecommerce.notification.infrastructure.EmailSenderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationTemplateRepository templateRepository;
    private final NotificationDeliveryAttemptRepository attemptRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final CustomerClient customerClient;
    private final EmailSenderService emailSenderService;
    private final ObjectMapper objectMapper;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationTemplateRepository templateRepository,
            NotificationDeliveryAttemptRepository attemptRepository,
            ProcessedEventRepository processedEventRepository,
            CustomerClient customerClient,
            EmailSenderService emailSenderService,
            ObjectMapper objectMapper) {
        this.notificationRepository = notificationRepository;
        this.templateRepository = templateRepository;
        this.attemptRepository = attemptRepository;
        this.processedEventRepository = processedEventRepository;
        this.customerClient = customerClient;
        this.emailSenderService = emailSenderService;
        this.objectMapper = objectMapper;
    }

    public void handleDomainEvent(String routingKey, String rawPayload) {
        JsonNode root;
        try {
            root = objectMapper.readTree(rawPayload);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Malformed event JSON payload", ex);
        }

        String eventId = root.hasNonNull("eventId")
                ? root.get("eventId").asText()
                : sha256(routingKey + ":" + rawPayload);

        if (processedEventRepository.existsById(eventId)) {
            log.info("Skipping duplicate eventId={} routingKey={}", eventId, routingKey);
            return;
        }

        UUID customerId = UUID.fromString(root.get("customerId").asText());
        String recipientEmail = root.hasNonNull("recipientEmail") ? root.get("recipientEmail").asText() : null;
        String fullName = root.hasNonNull("fullName") ? root.get("fullName").asText() : "Customer";

        if (!StringUtils.hasText(recipientEmail)) {
            var customerInfo = customerClient.getCustomer(customerId);
            recipientEmail = customerInfo.email();
            if (!root.hasNonNull("fullName") && StringUtils.hasText(customerInfo.fullName())) {
                fullName = customerInfo.fullName();
            }
        }

        String templateCode = resolveTemplateCode(routingKey);
        NotificationTemplate template = templateRepository.findByCodeAndActiveTrue(templateCode)
                .orElseThrow(() -> new IllegalStateException("Missing active template: " + templateCode));

        Map<String, String> vars = buildTemplateVars(root, fullName);
        String subject = render(template.getSubjectTemplate(), vars);
        String htmlBody = render(template.getHtmlTemplate(), vars);
        String refId = root.hasNonNull("orderId") ? root.get("orderId").asText() : customerId.toString();

        Notification notification = notificationRepository.save(new Notification(
                UUID.randomUUID(),
                customerId,
                recipientEmail,
                routingKey,
                refId,
                subject,
                htmlBody,
                NotificationStatus.PENDING
        ));

        try {
            emailSenderService.sendHtmlEmail(recipientEmail, subject, htmlBody);
            notification.setStatus(NotificationStatus.SENT);
            notificationRepository.save(notification);
            attemptRepository.save(new NotificationDeliveryAttempt(
                    UUID.randomUUID(), notification.getId(), 1, DeliveryAttemptStatus.SENT, null));
            processedEventRepository.save(new ProcessedEvent(
                    eventId, routingKey, MDC.get("correlationId")));
            log.info("Sent notification id={} event={} to={}", notification.getId(), routingKey, recipientEmail);
        } catch (Exception ex) {
            notification.setStatus(NotificationStatus.FAILED);
            notificationRepository.save(notification);
            attemptRepository.save(new NotificationDeliveryAttempt(
                    UUID.randomUUID(), notification.getId(), 1, DeliveryAttemptStatus.FAILED, ex.getMessage()));
            log.error("Notification delivery failed id={} event={}: {}", notification.getId(), routingKey, ex.getMessage());
            throw ex;
        }
    }

    @Transactional
    public NotificationResponse retryNotification(UUID notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        int nextAttempt = (int) attemptRepository.countByNotificationId(notificationId) + 1;
        try {
            emailSenderService.sendHtmlEmail(
                    notification.getRecipientEmail(), notification.getSubject(), notification.getHtmlBody());
            notification.setStatus(NotificationStatus.SENT);
            notificationRepository.save(notification);
            attemptRepository.save(new NotificationDeliveryAttempt(
                    UUID.randomUUID(), notificationId, nextAttempt, DeliveryAttemptStatus.SENT, null));
        } catch (Exception ex) {
            notification.setStatus(NotificationStatus.FAILED);
            notificationRepository.save(notification);
            attemptRepository.save(new NotificationDeliveryAttempt(
                    UUID.randomUUID(), notificationId, nextAttempt, DeliveryAttemptStatus.FAILED, ex.getMessage()));
            throw ex;
        }
        return toResponse(notification);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> getMyNotifications(UUID customerId, Pageable pageable) {
        return notificationRepository.findAllByCustomerIdOrderByCreatedAtDesc(customerId, pageable)
                .map(this::toResponse);
    }

    @Transactional
    public NotificationResponse markAsRead(UUID customerId, UUID notificationId) {
        Notification n = notificationRepository.findByIdAndCustomerId(notificationId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        n.setRead(true);
        notificationRepository.save(n);
        return toResponse(n);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listAll(Pageable pageable) {
        return notificationRepository.findAll(pageable).map(this::toResponse);
    }

    private String resolveTemplateCode(String routingKey) {
        return switch (routingKey) {
            case "customer.registered", "auth.user.registered" -> "CUSTOMER_REGISTERED";
            case "order.created" -> "ORDER_CREATED";
            case "order.cancelled" -> "ORDER_CANCELLED";
            case "order.expired" -> "ORDER_EXPIRED";
            default -> "ORDER_STATUS_UPDATED";
        };
    }

    private Map<String, String> buildTemplateVars(JsonNode root, String fullName) {
        Map<String, String> vars = new HashMap<>();
        vars.put("fullName", escapeHtml(fullName));
        vars.put("orderNumber", escapeHtml(root.path("orderNumber").asText("")));
        vars.put("status", escapeHtml(root.path("status").asText("")));
        vars.put("subtotalAmount", escapeHtml(root.path("subtotalAmount").asText("0.00")));
        vars.put("deliveryFee", escapeHtml(root.path("deliveryFee").asText("0.00")));
        vars.put("totalAmount", escapeHtml(root.path("totalAmount").asText("0.00")));
        vars.put("currency", escapeHtml(root.path("currency").asText("INR")));
        vars.put("reason", escapeHtml(root.path("reason").asText("Cancelled")));

        StringBuilder rows = new StringBuilder();
        JsonNode itemsNode = root.get("items");
        if (itemsNode != null && itemsNode.isArray()) {
            for (JsonNode item : itemsNode) {
                rows.append("<tr><td>")
                        .append(escapeHtml(item.path("productName").asText("Item")))
                        .append("</td><td>")
                        .append(item.path("quantity").asInt(1))
                        .append("</td><td>")
                        .append(escapeHtml(item.path("unitPrice").asText("0.00")))
                        .append("</td><td>")
                        .append(escapeHtml(item.path("lineTotal").asText("0.00")))
                        .append("</td></tr>");
            }
        }
        vars.put("itemsRows", rows.toString());
        return vars;
    }

    private String render(String template, Map<String, String> vars) {
        String out = template;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            out = out.replace("{{" + e.getKey() + "}}", e.getValue());
        }
        return out;
    }

    private String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private String sha256(String raw) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(), n.getCustomerId(), n.getRecipientEmail(),
                n.getEventType(), n.getReferenceId(), n.getSubject(),
                n.getHtmlBody(), n.getStatus(), n.isRead(), n.getCreatedAt()
        );
    }
}
