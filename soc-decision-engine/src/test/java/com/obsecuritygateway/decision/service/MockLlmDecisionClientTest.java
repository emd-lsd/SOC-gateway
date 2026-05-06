package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.service.client.MockLlmDecisionClient;
import com.obsecuritygateway.decision.service.client.RuleBasedDecisionClient;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockLlmDecisionClientTest {

    @Test
    void simulatesCriticalStructuredOutput() {
        var properties = SocDecisionPropertiesFactory.defaults();
        var ruleBased = new RuleBasedDecisionClient(properties);
        var client = new MockLlmDecisionClient(properties, ruleBased);

        IncidentPromptContext context = new IncidentPromptContext();
        context.setAttackType(AttackType.BOLA);
        context.setBaselineMedian(BigDecimal.valueOf(3));
        context.setCurrentWindowValue(BigDecimal.valueOf(30));
        context.setRobustZScore(BigDecimal.valueOf(4.5));

        AiVerdictResponse verdict = client.analyze(context, "prompt");

        assertEquals(RiskLevel.CRITICAL, verdict.getRiskLevel());
        assertEquals(0.95, verdict.getConfidenceScore());
        assertTrue(verdict.getReasoningSummary().contains("BOLA-перебору"));
    }
}
