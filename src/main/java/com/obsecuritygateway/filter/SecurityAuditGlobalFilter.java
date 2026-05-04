package com.obsecuritygateway.filter;

import com.obsecuritygateway.dto.RawApiLogDto;
import com.obsecuritygateway.service.RawApiLogProducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

@Component
public class SecurityAuditGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(SecurityAuditGlobalFilter.class);

    private static final String TPP_ID_HEADER = "X-TPP-ID";
    private static final String UNKNOWN_TPP_ID = "unknown";
    private static final String BLOCK_KEY_PREFIX = "block:tpp:";

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final RawApiLogProducer rawApiLogProducer;

    public SecurityAuditGlobalFilter(
            ReactiveRedisTemplate<String, String> redisTemplate,
            RawApiLogProducer rawApiLogProducer
    ) {
        this.redisTemplate = redisTemplate;
        this.rawApiLogProducer = rawApiLogProducer;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String tppId = resolveTppId(request);

        return isBlocked(tppId)
                .flatMap(blocked -> {
                    if (blocked) {
                        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                        publishAuditLog(request, tppId, HttpStatus.FORBIDDEN.value());
                        return exchange.getResponse().setComplete();
                    }

                    return chain.filter(exchange)
                            .doFinally(signalType -> publishAuditLog(request, tppId, resolveResponseStatus(exchange)));
                });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    private Mono<Boolean> isBlocked(String tppId) {
        if (UNKNOWN_TPP_ID.equals(tppId)) {
            return Mono.just(false);
        }

        return redisTemplate.hasKey(BLOCK_KEY_PREFIX + tppId)
                .defaultIfEmpty(false)
                .onErrorResume(error -> {
                    log.warn("Failed to check Redis block key for TPP {}, allowing request", tppId, error);
                    return Mono.just(false);
                });
    }

    private String resolveTppId(ServerHttpRequest request) {
        String tppId = request.getHeaders().getFirst(TPP_ID_HEADER);
        if (tppId == null || tppId.isBlank()) {
            return UNKNOWN_TPP_ID;
        }
        return tppId.trim();
    }

    private int resolveResponseStatus(ServerWebExchange exchange) {
        HttpStatusCode statusCode = exchange.getResponse().getStatusCode();
        if (statusCode == null) {
            return HttpStatus.OK.value();
        }
        return statusCode.value();
    }

    private void publishAuditLog(ServerHttpRequest request, String tppId, int responseStatus) {
        RawApiLogDto event = new RawApiLogDto(
                UUID.randomUUID(),
                Instant.now(),
                tppId,
                request.getMethod().name(),
                request.getURI().getRawPath(),
                responseStatus
        );

        rawApiLogProducer.send(event).subscribe();
    }
}
