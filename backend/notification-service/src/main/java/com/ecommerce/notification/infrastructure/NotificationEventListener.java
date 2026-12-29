package com.ecommerce.notification.infrastructure;

import com.ecommerce.notification.application.NotificationService;
import com.ecommerce.notification.common.web.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class NotificationEventListener {

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMqConfig.NOTIFICATION_QUEUE)
    public void onMessage(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        String cid = message.getMessageProperties().getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER);
        if (!StringUtils.hasText(cid)) {
            cid = UUID.randomUUID().toString();
        }
        MDC.put(CorrelationIdFilter.CORRELATION_ID_MDC_KEY, cid);
        try {
            notificationService.handleDomainEvent(routingKey, payload);
        } finally {
            MDC.remove(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        }
    }
}
