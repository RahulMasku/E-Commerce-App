package com.ecommerce.order.infrastructure;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE_NAME = "ecommerce.events";

    @Bean
    public TopicExchange ecommerceEventsExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }
}
