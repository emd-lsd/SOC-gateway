package com.obsecuritygateway.decision.service.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.service.AiVerdictValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "RUN_LLM_PROVIDER_TESTS", matches = "true")
class OpenAiCompatibleDecisionClientProviderIT {

    @Test
    void callsConfiguredOpenAiCompatibleProviderAndParsesStructuredVerdict() throws Exception {
        SocDecisionProperties properties = new SocDecisionProperties();
        properties.getLlm().setApiKey(requiredEnv("SOC_LLM_API_KEY"));
        properties.getLlm().setBaseUrl(envOrDefault("SOC_LLM_BASE_URL", "https://openrouter.ai/api/v1"));
        properties.getLlm().setModel(envOrDefault("SOC_LLM_MODEL", "openai/gpt-oss-20b:free"));
        properties.getLlm().setTemperature(0.0);
        properties.getLlm().setMaxCompletionTokens(700);
        properties.getLlm().setTimeout(Duration.ofSeconds(45));
        properties.getLlm().setReferer(envOrDefault("SOC_LLM_REFERER", "http://localhost"));
        properties.getLlm().setTitle(envOrDefault("SOC_LLM_TITLE", "ob-security-gateway-provider-test"));

        OpenAiCompatibleDecisionClient client = new OpenAiCompatibleDecisionClient(
                properties,
                new ObjectMapper().registerModule(new JavaTimeModule())
        );

        AiVerdictResponse verdict = client.analyze(context(), prompt());

        new AiVerdictValidator().validate(verdict);
        System.out.println("LLM provider verdict:");
        System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(verdict));
        assertThat(verdict.getAttackType()).isEqualTo(AttackType.BOLA);
        assertThat(verdict.getConfidenceScore()).isBetween(0.0, 1.0);
        assertThat(verdict.getReasoningSummary()).isNotBlank();
    }

    private IncidentPromptContext context() {
        IncidentPromptContext context = new IncidentPromptContext();
        context.setIncidentId("provider-it-incident");
        context.setTppId("provider_it_client");
        context.setAttackType(AttackType.BOLA);
        context.setTrippedMetric("Unique_Account_IDs_Count");
        context.setBaselineMedian(BigDecimal.valueOf(3.0));
        context.setBaselineMad(BigDecimal.ZERO);
        context.setCurrentWindowValue(BigDecimal.valueOf(30.0));
        context.setRobustZScore(BigDecimal.valueOf(4.5));
        context.setThreshold(BigDecimal.valueOf(3.5));
        context.setRecentEndpointsAccessed(List.of("/api/v1/accounts/101", "/api/v1/accounts/102"));
        return context;
    }

    private String prompt() {
        return """
                You are an AI-as-a-Judge service for an Open Banking SOC prototype.
                Return only valid compact JSON. Do not use markdown.
                Required schema:
                {
                  "risk_level": "LOW|MEDIUM|HIGH|CRITICAL",
                  "confidence_score": 0.0,
                  "attack_type": "BOLA|BFLA|RATE_ABUSE|UNKNOWN",
                  "recommended_action": "ALLOW|MONITOR|MANUAL_REVIEW|IMMEDIATE_BLOCK",
                  "block_ttl_seconds": 0,
                  "reasoning_summary": "short explanation"
                }
                Incident: TPP provider_it_client accessed 30 unique accounts in a short window.
                Baseline median is 3, MAD is 0, robust z-score is 4.5 and threshold is 3.5.
                Treat this as a BOLA candidate and produce a reasonable security verdict.
                """;
    }

    private static String requiredEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required");
        }
        return value;
    }

    private static String envOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
