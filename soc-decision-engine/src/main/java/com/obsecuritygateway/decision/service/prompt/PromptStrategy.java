package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;

public interface PromptStrategy {

    AttackType supports();

    IncidentPromptContext buildContext(IncidentEntity incident);

    String buildPrompt(IncidentPromptContext context, String outputSchema);
}
