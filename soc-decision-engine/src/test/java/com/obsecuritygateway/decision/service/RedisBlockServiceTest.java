package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisBlockServiceTest {

    @Test
    void writesGatewayCompatibleBlockKeyWithTtl() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        RedisBlockService service = new RedisBlockService(redisTemplate, SocDecisionPropertiesFactory.defaults(), new ObjectMapper());

        String key = service.block("client_A", "incident-1", "response-1", "reason", Duration.ofSeconds(60));

        assertEquals("block:tpp:client_A", key);
        verify(valueOperations).set(eq("block:tpp:client_A"), startsWith("{"), eq(Duration.ofSeconds(60)));
    }
}
