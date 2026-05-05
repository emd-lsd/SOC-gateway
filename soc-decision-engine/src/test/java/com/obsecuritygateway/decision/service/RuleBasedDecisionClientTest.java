package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.service.client.RuleBasedDecisionClient;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RuleBasedDecisionClientTest {

    @Test
    void returnsCriticalBlockForBolaSpike() {
        RuleBasedDecisionClient client = new RuleBasedDecisionClient(SocDecisionPropertiesFactory.defaults());

        AiVerdictResponse verdict = client.analyze(context(3, 25, 4.5), "prompt");

        assertEquals(RiskLevel.CRITICAL, verdict.getRiskLevel());
        assertEquals(RecommendedAction.IMMEDIATE_BLOCK, verdict.getRecommendedAction());
        assertEquals(AttackType.BOLA, verdict.getAttackType());
    }

    @Test
    void returnsManualReviewWhenIncreaseIsTooSmall() {
        RuleBasedDecisionClient client = new RuleBasedDecisionClient(SocDecisionPropertiesFactory.defaults());

        AiVerdictResponse verdict = client.analyze(context(20, 25, 4.5), "prompt");

        assertEquals(RiskLevel.MEDIUM, verdict.getRiskLevel());
        assertEquals(RecommendedAction.MANUAL_REVIEW, verdict.getRecommendedAction());
    }

    private IncidentPromptContext context(double baseline, double current, double score) {
        IncidentPromptContext context = new IncidentPromptContext();
        context.setAttackType(AttackType.BOLA);
        context.setBaselineMedian(BigDecimal.valueOf(baseline));
        context.setCurrentWindowValue(BigDecimal.valueOf(current));
        context.setRobustZScore(BigDecimal.valueOf(score));
        return context;
    }
}
