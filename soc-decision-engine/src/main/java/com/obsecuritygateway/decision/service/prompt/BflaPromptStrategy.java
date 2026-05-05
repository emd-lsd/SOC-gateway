package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;
import org.springframework.stereotype.Component;

@Component
public class BflaPromptStrategy extends AbstractPromptStrategy {

    @Override
    public AttackType supports() {
        return AttackType.BFLA;
    }

    @Override
    public IncidentPromptContext buildContext(IncidentEntity incident) {
        return baseContext(
                incident,
                AttackType.BFLA,
                "Classify whether the incident is consistent with broken function level authorization. This strategy is reserved until Flink emits privileged method metrics."
        );
    }

    @Override
    public String buildPrompt(IncidentPromptContext context, String outputSchema) {
        return renderPrompt(context, outputSchema);
    }
}
