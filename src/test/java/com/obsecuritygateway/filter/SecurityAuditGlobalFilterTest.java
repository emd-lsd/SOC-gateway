package com.obsecuritygateway.filter;

import com.obsecuritygateway.dto.RawApiLogDto;
import com.obsecuritygateway.service.RawApiLogProducer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecurityAuditGlobalFilterTest {

    private final ReactiveRedisTemplate<String, String> redisTemplate = mock(ReactiveRedisTemplate.class);
    private final RawApiLogProducer rawApiLogProducer = mock(RawApiLogProducer.class);
    private final GatewayFilterChain chain = mock(GatewayFilterChain.class);
    private final SecurityAuditGlobalFilter filter = new SecurityAuditGlobalFilter(redisTemplate, rawApiLogProducer);

    @Test
    void blocksRequestWhenRedisBlockKeyExists() {
        MockServerWebExchange exchange = exchange("client_A", "/api/v1/accounts/999");
        when(redisTemplate.hasKey("block:tpp:client_A")).thenReturn(Mono.just(true));
        when(rawApiLogProducer.send(any(RawApiLogDto.class))).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(exchange);
        RawApiLogDto event = capturedAuditEvent();
        assertThat(event.tppId()).isEqualTo("client_A");
        assertThat(event.endpoint()).isEqualTo("/api/v1/accounts/999");
        assertThat(event.responseStatus()).isEqualTo(403);
    }

    @Test
    void allowsRequestWhenRedisBlockKeyDoesNotExist() {
        MockServerWebExchange exchange = exchange("client_B", "/api/v1/accounts/123");
        when(redisTemplate.hasKey("block:tpp:client_B")).thenReturn(Mono.just(false));
        when(chain.filter(exchange)).thenReturn(Mono.fromRunnable(() -> exchange.getResponse().setStatusCode(HttpStatus.ACCEPTED)));
        when(rawApiLogProducer.send(any(RawApiLogDto.class))).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(chain).filter(exchange);
        RawApiLogDto event = capturedAuditEvent();
        assertThat(event.tppId()).isEqualTo("client_B");
        assertThat(event.endpoint()).isEqualTo("/api/v1/accounts/123");
        assertThat(event.responseStatus()).isEqualTo(202);
    }

    @Test
    void allowsUnknownTppWithoutRedisLookup() {
        MockServerWebExchange exchange = exchange(null, "/api/v1/accounts/10");
        when(chain.filter(exchange)).thenReturn(Mono.empty());
        when(rawApiLogProducer.send(any(RawApiLogDto.class))).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(redisTemplate, never()).hasKey(any());
        verify(chain).filter(exchange);
        RawApiLogDto event = capturedAuditEvent();
        assertThat(event.tppId()).isEqualTo("unknown");
        assertThat(event.responseStatus()).isEqualTo(200);
    }

    @Test
    void allowsRequestWhenRedisCheckFails() {
        MockServerWebExchange exchange = exchange("client_C", "/api/v1/accounts/7");
        when(redisTemplate.hasKey("block:tpp:client_C")).thenReturn(Mono.error(new IllegalStateException("Redis down")));
        when(chain.filter(exchange)).thenReturn(Mono.empty());
        when(rawApiLogProducer.send(any(RawApiLogDto.class))).thenReturn(Mono.empty());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(exchange);
        RawApiLogDto event = capturedAuditEvent();
        assertThat(event.tppId()).isEqualTo("client_C");
        assertThat(event.responseStatus()).isEqualTo(200);
    }

    private MockServerWebExchange exchange(String tppId, String path) {
        MockServerHttpRequest.BaseBuilder<?> requestBuilder = MockServerHttpRequest.get(path);
        if (tppId != null) {
            requestBuilder.header("X-TPP-ID", tppId);
        }
        return MockServerWebExchange.from(requestBuilder);
    }

    private RawApiLogDto capturedAuditEvent() {
        ArgumentCaptor<RawApiLogDto> captor = ArgumentCaptor.forClass(RawApiLogDto.class);
        verify(rawApiLogProducer).send(captor.capture());
        return captor.getValue();
    }
}
