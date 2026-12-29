package com.ecommerce.delivery;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DeliveryServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
