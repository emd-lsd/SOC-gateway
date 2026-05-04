package com.obsecuritygateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "security.audit.kafka-topic-auto-create=false")
class ObSecurityGatewayApplicationTests {

    @Test
    void contextLoads() {
    }

}
