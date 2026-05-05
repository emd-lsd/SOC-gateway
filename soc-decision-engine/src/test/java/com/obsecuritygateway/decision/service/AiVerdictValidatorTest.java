package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.RiskLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AiVerdictValidatorTest {

    private final AiVerdictValidator validator = new AiVerdictValidator();

    @Test
    void acceptsValidStructuredOutput() {
        assertDoesNotThrow(() -> validator.validate(validVerdict()));
    }

    @Test
    void rejectsInvalidConfidence() {
        AiVerdictResponse verdict = validVerdict();
        verdict.setConfidenceScore(1.2);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(verdict));
    }

    @Test
    void rejectsMissingAction() {
        AiVerdictResponse verdict = validVerdict();
        verdict.setRecommendedAction(null);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(verdict));
    }

    private AiVerdictResponse validVerdict() {
        AiVerdictResponse verdict = new AiVerdictResponse();
        verdict.setRiskLevel(RiskLevel.CRITICAL);
        verdict.setAttackType(AttackType.BOLA);
        verdict.setRecommendedAction(RecommendedAction.IMMEDIATE_BLOCK);
        verdict.setConfidenceScore(0.95);
        verdict.setBlockTtlSeconds(3600);
        return verdict;
    }
}
