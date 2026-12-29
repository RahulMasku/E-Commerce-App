package com.ecommerce.order.infrastructure;

import com.ecommerce.order.domain.OutboxEvent;
import com.ecommerce.order.domain.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(OutboxEventRepository outboxRepository, RabbitTemplate rabbitTemplate) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxRepository.findTop50ByStatusOrderByCreatedAtAsc("PENDING");
        for (OutboxEvent event : pending) {
            try {
                rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, event.getRoutingKey(), event.getPayload());
                event.markSent();
                outboxRepository.save(event);
                log.debug("Published outbox event id={} routingKey={}", event.getId(), event.getRoutingKey());
            } catch (Exception ex) {
                log.warn("Failed to publish outbox event id={}: {}", event.getId(), ex.getMessage());
            }
        }
    }
}
