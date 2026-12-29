package com.ecommerce.notification;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.containers.wait.strategy.Wait;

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
    GenericContainer<?> mailpitContainer() {
        return new GenericContainer<>("axllent/mailpit:latest")
                .withExposedPorts(1025, 8025)
                .waitingFor(Wait.forHttp("/api/v1/info").forPort(8025));
    }

    @Bean
    DynamicPropertyRegistrar dynamicProperties(
            RabbitMQContainer rabbitContainer,
            GenericContainer<?> mailpitContainer) {
        return registry -> {
            registry.add("spring.rabbitmq.host", rabbitContainer::getHost);
            registry.add("spring.rabbitmq.port", rabbitContainer::getAmqpPort);
            registry.add("spring.rabbitmq.username", rabbitContainer::getAdminUsername);
            registry.add("spring.rabbitmq.password", rabbitContainer::getAdminPassword);
            registry.add("spring.mail.host", mailpitContainer::getHost);
            registry.add("spring.mail.port", () -> mailpitContainer.getMappedPort(1025));
        };
    }
}
