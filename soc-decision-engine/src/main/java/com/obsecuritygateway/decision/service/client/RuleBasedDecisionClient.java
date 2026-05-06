package com.obsecuritygateway.decision.service.client;

import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.RiskLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class RuleBasedDecisionClient implements DecisionClientPort {

    private static final Logger log = LoggerFactory.getLogger(RuleBasedDecisionClient.class);

    private final SocDecisionProperties properties;

    public RuleBasedDecisionClient(SocDecisionProperties properties) {
        this.properties = properties;
    }

    @Override
    public AiVerdictResponse analyze(IncidentPromptContext context, String prompt) {
        boolean critical = isCriticalBola(context);
        log.info(
                "Rule-based decision evaluated: incident_id={}, tpp_id={}, attack_type={}, robust_z_score={}, current_value={}, baseline_median={}, critical={}",
                context.getIncidentId(),
                context.getTppId(),
                context.getAttackType(),
                context.getRobustZScore(),
                context.getCurrentWindowValue(),
                context.getBaselineMedian(),
                critical
        );
        AiVerdictResponse response = new AiVerdictResponse();
        response.setAttackType(context.getAttackType());
        response.setBlockTtlSeconds((int) properties.getDecision().getBlockTtl().toSeconds());
        if (critical) {
            response.setRiskLevel(RiskLevel.CRITICAL);
            response.setConfidenceScore(0.92);
            response.setRecommendedAction(RecommendedAction.IMMEDIATE_BLOCK);
            response.setReasoningSummary("Rule-based detector confirmed a BOLA-like spike above configured thresholds.");
            response.setReasoningText("The incident has a high robust z-score and a large increase in unique account identifiers compared with baseline.");
            response.setOperatorNote("Review recent endpoints and confirm whether TPP access pattern was expected.");
        } else {
            response.setRiskLevel(RiskLevel.MEDIUM);
            response.setConfidenceScore(0.70);
            response.setRecommendedAction(RecommendedAction.MANUAL_REVIEW);
            response.setReasoningSummary("The incident is anomalous but does not satisfy automatic blocking thresholds.");
            response.setReasoningText("The configured deterministic thresholds were not both exceeded.");
            response.setOperatorNote("Manual review is recommended before enforcement.");
        }
        return response;
    }

    private boolean isCriticalBola(IncidentPromptContext context) {
        if (context.getAttackType() != AttackType.BOLA) {
            return false;
        }
        BigDecimal robustZ = nullToZero(context.getRobustZScore());
        BigDecimal current = nullToZero(context.getCurrentWindowValue());
        BigDecimal baseline = nullToZero(context.getBaselineMedian());
        BigDecimal increase = current.subtract(baseline);
        return robustZ.compareTo(BigDecimal.valueOf(properties.getDecision().getCriticalZScore())) >= 0
                && increase.compareTo(BigDecimal.valueOf(properties.getDecision().getMinUniqueAccountsIncrease())) >= 0;
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
