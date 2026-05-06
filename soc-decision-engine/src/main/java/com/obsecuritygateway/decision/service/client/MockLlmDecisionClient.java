package com.obsecuritygateway.decision.service.client;

import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.RiskLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MockLlmDecisionClient implements DecisionClientPort {

    private static final Logger log = LoggerFactory.getLogger(MockLlmDecisionClient.class);

    private final SocDecisionProperties properties;
    private final RuleBasedDecisionClient ruleBasedDecisionClient;

    public MockLlmDecisionClient(SocDecisionProperties properties, RuleBasedDecisionClient ruleBasedDecisionClient) {
        this.properties = properties;
        this.ruleBasedDecisionClient = ruleBasedDecisionClient;
    }

    @Override
    public AiVerdictResponse analyze(IncidentPromptContext context, String prompt) {
        log.info("Mock LLM decision started: incident_id={}, tpp_id={}", context.getIncidentId(), context.getTppId());
        sleepIfConfigured();
        AiVerdictResponse response = ruleBasedDecisionClient.analyze(context, prompt);
        if (response.getRiskLevel() == RiskLevel.CRITICAL) {
            response.setConfidenceScore(properties.getMockLlm().getCriticalConfidence());
            response.setReasoningSummary("Партнер резко увеличил число уникальных обращений к счетам относительно своего baseline. Картина соответствует BOLA-перебору, рекомендуется немедленная блокировка.");
            response.setReasoningText("Mock LLM verdict: robust z-score и число уникальных account id значительно превышают нормальный профиль TPP. Это указывает на вероятную BOLA-атаку с перебором объектов доступа.");
            response.setRecommendedAction(RecommendedAction.IMMEDIATE_BLOCK);
        } else {
            response.setConfidenceScore(properties.getMockLlm().getMediumConfidence());
            response.setReasoningSummary("Сигнал выглядит подозрительным, но не достигает порога автоматической блокировки. Рекомендуется ручная проверка оператором SOC.");
        }
        return response;
    }

    private void sleepIfConfigured() {
        long delayMillis = properties.getMockLlm().getEnabledDelay().toMillis();
        if (delayMillis <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
