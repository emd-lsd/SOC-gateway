package com.obsecuritygateway.decision.dto;

import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;

import java.time.Instant;

public record IncidentFilterRequest(
        IncidentStatus status,
        RiskLevel riskLevel,
        String tppId,
        Instant from,
        Instant to,
        String search
) {
}
