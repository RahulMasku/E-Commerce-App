package com.ecommerce.order;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>("postgres:17-alpine");
    }

    @Bean
    RabbitMQContainer rabbitContainer() {
        return new RabbitMQContainer("rabbitmq:4-management-alpine");
    }

    @Bean
    DynamicPropertyRegistrar rabbitProperties(RabbitMQContainer rabbitContainer) {
        return registry -> {
            registry.add("spring.rabbitmq.host", rabbitContainer::getHost);
            registry.add("spring.rabbitmq.port", rabbitContainer::getAmqpPort);
            registry.add("spring.rabbitmq.username", rabbitContainer::getAdminUsername);
            registry.add("spring.rabbitmq.password", rabbitContainer::getAdminPassword);
        };
    }
}
