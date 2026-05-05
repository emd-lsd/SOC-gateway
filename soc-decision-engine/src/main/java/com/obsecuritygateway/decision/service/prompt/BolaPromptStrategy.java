package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;
import org.springframework.stereotype.Component;

@Component
public class BolaPromptStrategy extends AbstractPromptStrategy {

    @Override
    public AttackType supports() {
        return AttackType.BOLA;
    }

    @Override
    public IncidentPromptContext buildContext(IncidentEntity incident) {
        return baseContext(
                incident,
                AttackType.BOLA,
                "Classify whether the spike in unique account/resource identifiers is consistent with BOLA horizontal object enumeration. Recommend blocking only for high-confidence malicious enumeration."
        );
    }

    @Override
    public String buildPrompt(IncidentPromptContext context, String outputSchema) {
        return renderPrompt(context, outputSchema);
    }
}
