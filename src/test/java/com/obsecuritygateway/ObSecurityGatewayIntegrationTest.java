package com.obsecuritygateway;

import com.obsecuritygateway.dto.RawApiLogDto;
import com.obsecuritygateway.service.RawApiLogProducer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "security.audit.kafka-topic-auto-create=false"
)
class ObSecurityGatewayIntegrationTest {

    private static final Set<String> BLOCKED_KEYS = ConcurrentHashMap.newKeySet();

    @LocalServerPort
    private int port;

    private WebTestClient webTestClient;

    @Autowired
    private RawApiLogProducer rawApiLogProducer;

    @BeforeEach
    void setUpWebTestClient() {
        webTestClient = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @Test
    void routesAllowedRequestToMockBackendAndPublishesAuditEvent() {
        BLOCKED_KEYS.clear();

        webTestClient.get()
                .uri("/api/v1/accounts/123")
                .header("X-TPP-ID", "client_allowed_it")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.service").isEqualTo("mock-core-banking")
                .jsonPath("$.method").isEqualTo("GET");

        RawApiLogDto event = capturedAuditEvent();
        assertThat(event.tppId()).isEqualTo("client_allowed_it");
        assertThat(event.endpoint()).isEqualTo("/api/v1/accounts/123");
        assertThat(event.responseStatus()).isEqualTo(200);
    }

    @Test
    void blocksRequestWhenRedisBlockKeyExistsAndPublishesForbiddenAuditEvent() {
        BLOCKED_KEYS.clear();
        BLOCKED_KEYS.add("block:tpp:client_blocked_it");

        webTestClient.get()
                .uri("/api/v1/accounts/999")
                .header("X-TPP-ID", "client_blocked_it")
                .exchange()
                .expectStatus().isForbidden();

        RawApiLogDto event = capturedAuditEvent();
        assertThat(event.tppId()).isEqualTo("client_blocked_it");
        assertThat(event.endpoint()).isEqualTo("/api/v1/accounts/999");
        assertThat(event.responseStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    }

    private RawApiLogDto capturedAuditEvent() {
        ArgumentCaptor<RawApiLogDto> captor = ArgumentCaptor.forClass(RawApiLogDto.class);
        verify(rawApiLogProducer, atLeastOnce()).send(captor.capture());
        return captor.getAllValues().get(captor.getAllValues().size() - 1);
    }

    @org.springframework.boot.test.context.TestConfiguration
    static class TestConfig {

        @Bean
        @Primary
        @SuppressWarnings("unchecked")
        ReactiveRedisTemplate<String, String> reactiveRedisTemplate() {
            ReactiveRedisTemplate<String, String> redisTemplate = mock(ReactiveRedisTemplate.class);
            when(redisTemplate.hasKey(any())).thenAnswer(invocation -> {
                String key = invocation.getArgument(0);
                return Mono.just(BLOCKED_KEYS.contains(key));
            });
            return redisTemplate;
        }

        @Bean
        @Primary
        RawApiLogProducer rawApiLogProducer() {
            RawApiLogProducer producer = mock(RawApiLogProducer.class);
            when(producer.send(any(RawApiLogDto.class))).thenReturn(Mono.empty());
            return producer;
        }
    }
}
