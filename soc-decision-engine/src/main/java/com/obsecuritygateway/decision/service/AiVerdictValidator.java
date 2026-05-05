package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import org.springframework.stereotype.Component;

@Component
public class AiVerdictValidator {

    private static final int MAX_BLOCK_TTL_SECONDS = 86_400;

    public void validate(AiVerdictResponse verdict) {
        if (verdict == null) {
            throw new IllegalArgumentException("AI verdict must not be null");
        }
        if (verdict.getRiskLevel() == null) {
            throw new IllegalArgumentException("risk_level is required");
        }
        if (verdict.getAttackType() == null) {
            throw new IllegalArgumentException("attack_type is required");
        }
        if (verdict.getRecommendedAction() == null) {
            throw new IllegalArgumentException("recommended_action is required");
        }
        if (verdict.getConfidenceScore() < 0.0 || verdict.getConfidenceScore() > 1.0) {
            throw new IllegalArgumentException("confidence_score must be in range 0.0..1.0");
        }
        if (verdict.getBlockTtlSeconds() < 0 || verdict.getBlockTtlSeconds() > MAX_BLOCK_TTL_SECONDS) {
            throw new IllegalArgumentException("block_ttl_seconds must be in range 0..86400");
        }
    }
}
