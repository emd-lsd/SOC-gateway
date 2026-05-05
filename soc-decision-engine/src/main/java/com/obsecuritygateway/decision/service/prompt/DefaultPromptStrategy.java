package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;
import org.springframework.stereotype.Component;

@Component
public class DefaultPromptStrategy extends AbstractPromptStrategy {

    @Override
    public AttackType supports() {
        return AttackType.UNKNOWN;
    }

    @Override
    public IncidentPromptContext buildContext(IncidentEntity incident) {
        return baseContext(
                incident,
                AttackType.UNKNOWN,
                "Classify the anomaly conservatively. Prefer MANUAL_REVIEW when the attack type is not mapped to a dedicated strategy."
        );
    }

    @Override
    public String buildPrompt(IncidentPromptContext context, String outputSchema) {
        return renderPrompt(context, outputSchema);
    }
}
