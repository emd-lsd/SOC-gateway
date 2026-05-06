package com.obsecuritygateway.decision.service.client;

import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class DecisionClientRouter {

    private static final Logger log = LoggerFactory.getLogger(DecisionClientRouter.class);

    private final SocDecisionProperties properties;
    private final MockLlmDecisionClient mockLlmDecisionClient;
    private final RuleBasedDecisionClient ruleBasedDecisionClient;
    private final OpenAiCompatibleDecisionClient openAiCompatibleDecisionClient;

    public DecisionClientRouter(SocDecisionProperties properties,
                                MockLlmDecisionClient mockLlmDecisionClient,
                                RuleBasedDecisionClient ruleBasedDecisionClient,
                                OpenAiCompatibleDecisionClient openAiCompatibleDecisionClient) {
        this.properties = properties;
        this.mockLlmDecisionClient = mockLlmDecisionClient;
        this.ruleBasedDecisionClient = ruleBasedDecisionClient;
        this.openAiCompatibleDecisionClient = openAiCompatibleDecisionClient;
    }

    public AiVerdictResponse analyze(IncidentPromptContext context, String prompt) {
        String mode = properties.getDecision().getMode();
        log.debug("Routing decision request: incident_id={}, tpp_id={}, mode={}", context.getIncidentId(), context.getTppId(), mode);
        if ("mock-llm".equalsIgnoreCase(mode)) {
            return mockLlmDecisionClient.analyze(context, prompt);
        }
        if ("rule-based".equalsIgnoreCase(mode)) {
            return ruleBasedDecisionClient.analyze(context, prompt);
        }
        if ("llm-with-rule-fallback".equalsIgnoreCase(mode)) {
            try {
                return openAiCompatibleDecisionClient.analyze(context, prompt);
            } catch (RuntimeException ex) {
                log.warn(
                        "LLM decision failed, falling back to rule-based verdict: incident_id={}, tpp_id={}, error={}",
                        context.getIncidentId(),
                        context.getTppId(),
                        ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()
                );
                return ruleBasedDecisionClient.analyze(context, prompt);
            }
        }
        if ("llm".equalsIgnoreCase(mode) || "ollama".equalsIgnoreCase(mode)) {
            return openAiCompatibleDecisionClient.analyze(context, prompt);
        }
        throw new IllegalArgumentException("Unsupported soc.decision.mode: " + mode);
    }

    public String providerName() {
        String mode = properties.getDecision().getMode();
        if ("mock-llm".equalsIgnoreCase(mode)) {
            return "mock-llm";
        }
        if ("rule-based".equalsIgnoreCase(mode)) {
            return "rule-based";
        }
        return properties.getLlm().getProvider();
    }

    public String modelName() {
        String mode = properties.getDecision().getMode();
        if ("mock-llm".equalsIgnoreCase(mode)) {
            return "mock-deterministic-v1";
        }
        if ("rule-based".equalsIgnoreCase(mode)) {
            return "rule-based-v1";
        }
        return properties.getLlm().getModel();
    }
}
