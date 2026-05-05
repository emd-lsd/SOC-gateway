package com.obsecuritygateway.decision.service.client;

import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;

public interface DecisionClientPort {

    AiVerdictResponse analyze(IncidentPromptContext context, String prompt);
}
