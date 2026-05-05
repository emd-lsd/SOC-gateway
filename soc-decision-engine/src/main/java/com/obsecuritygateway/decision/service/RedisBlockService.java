package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.config.SocDecisionProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;

@Service
public class RedisBlockService {

    private final StringRedisTemplate redisTemplate;
    private final SocDecisionProperties properties;
    private final ObjectMapper objectMapper;

    public RedisBlockService(StringRedisTemplate redisTemplate, SocDecisionProperties properties, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public String block(String tppId, String incidentId, String responseId, String reason, Duration ttl) {
        String key = properties.getRedis().getBlockKeyPrefix() + tppId;
        try {
            String value = objectMapper.writeValueAsString(Map.of(
                    "incident_id", incidentId,
                    "response_id", responseId,
                    "reason", reason == null ? "Automated SOC block" : reason,
                    "source", properties.getDecision().getMode(),
                    "ttl_seconds", ttl.toSeconds()
            ));
            redisTemplate.opsForValue().set(key, value, ttl);
            return key;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to write Redis block key " + key, ex);
        }
    }

    public void unblock(String tppId) {
        redisTemplate.delete(properties.getRedis().getBlockKeyPrefix() + tppId);
    }
}
