package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PromptStrategyResolver {

    public static final String UNIQUE_ACCOUNT_IDS_COUNT = "Unique_Account_IDs_Count";
    public static final String PRIVILEGED_METHODS_RATE = "Privileged_Methods_Rate";

    private final Map<AttackType, PromptStrategy> strategies = new EnumMap<>(AttackType.class);

    public PromptStrategyResolver(List<PromptStrategy> strategies) {
        for (PromptStrategy strategy : strategies) {
            this.strategies.put(strategy.supports(), strategy);
        }
    }

    public PromptStrategy resolve(IncidentEntity incident) {
        AttackType attackType = detectAttackType(incident.getTrippedMetric());
        return strategies.getOrDefault(attackType, strategies.get(AttackType.UNKNOWN));
    }

    public AttackType detectAttackType(String trippedMetric) {
        if (UNIQUE_ACCOUNT_IDS_COUNT.equals(trippedMetric)) {
            return AttackType.BOLA;
        }
        if (PRIVILEGED_METHODS_RATE.equals(trippedMetric)) {
            return AttackType.BFLA;
        }
        return AttackType.UNKNOWN;
    }
}
