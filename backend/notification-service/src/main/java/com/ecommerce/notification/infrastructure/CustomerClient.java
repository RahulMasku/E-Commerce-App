package com.ecommerce.notification.infrastructure;

import com.ecommerce.notification.common.exception.BusinessException;
import com.ecommerce.notification.common.web.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Component
public class CustomerClient {

    private final RestClient restClient;
    private final String internalSecret;
    private final ObjectMapper objectMapper;

    public CustomerClient(
            @Value("${app.clients.customer-url}") String customerUrl,
            @Value("${app.security.internal-service-secret}") String internalSecret,
            ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().baseUrl(customerUrl).build();
        this.internalSecret = internalSecret;
        this.objectMapper = objectMapper;
    }

    public CustomerInfo getCustomer(UUID customerId) {
        try {
            var req = restClient.get()
                    .uri("/api/v1/customers/{id}", customerId)
                    .header("X-Internal-Service-Token", internalSecret);
            String cid = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
            if (cid != null) {
                req.header(CorrelationIdFilter.CORRELATION_ID_HEADER, cid);
            }
            String body = req.retrieve().body(String.class);
            JsonNode d = objectMapper.readTree(body).get("data");
            return new CustomerInfo(
                    UUID.fromString(d.get("id").asText()),
                    d.path("email").asText(),
                    d.path("fullName").asText("Customer")
            );
        } catch (Exception ex) {
            throw new BusinessException("Unable to fetch customer email for notification", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public record CustomerInfo(UUID id, String email, String fullName) {
    }
}
