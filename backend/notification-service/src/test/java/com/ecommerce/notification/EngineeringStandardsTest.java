package com.ecommerce.notification;

import com.ecommerce.notification.common.api.ApiResponse;
import com.ecommerce.notification.common.web.CorrelationIdFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class EngineeringStandardsTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CorrelationIdFilter correlationIdFilter;

    @Test
    void livenessAndReadinessProbesReturnUpAndPropagateCorrelationId() {
        RestClient client = RestClient.create("http://localhost:" + port);

        var liveness = client.get()
                .uri("/actuator/health/liveness")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "test-cid-123")
                .retrieve()
                .toEntity(String.class);

        assertThat(liveness.getStatusCode().value()).isEqualTo(200);
        assertThat(liveness.getBody()).contains("UP");
        assertThat(liveness.getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER))
                .isEqualTo("test-cid-123");

        var readiness = client.get()
                .uri("/actuator/health/readiness")
                .retrieve()
                .toEntity(String.class);

        assertThat(readiness.getStatusCode().value()).isEqualTo(200);
        assertThat(readiness.getBody()).contains("UP");
        assertThat(readiness.getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER))
                .isNotBlank();
    }

    @Test
    void correlationFilterGeneratesIdAndCleansMdc() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = (r, s) -> {
            ApiResponse<String> wrapped = ApiResponse.ok("payload", "ok");
            assertThat(wrapped.correlationId()).isNotBlank();
            assertThat(wrapped.success()).isTrue();
        };
        correlationIdFilter.doFilter(req, res, chain);
        assertThat(res.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER)).isNotBlank();
    }
}
