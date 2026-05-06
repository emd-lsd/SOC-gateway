package com.obsecuritygateway.decision.dto;

import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.entity.AiVerdictEntity;

import java.math.BigDecimal;

public record IncidentResponse(
        String incidentId,
        String tppId,
        String status,
        String riskLevel,
        String eventTimestamp,
        String createdAt,
        String trippedMetric,
        BigDecimal currentWindowValue,
        BigDecimal robustZScore
) {

    public static IncidentResponse from(IncidentEntity entity) {
        return new IncidentResponse(
                entity.getIncidentId(),
                entity.getTpp().getClientId(),
                entity.getStatus().name(),
                entity.getAiVerdict() == null ? null : entity.getAiVerdict().getRiskLevel().name(),
                entity.getEventTimestamp().toString(),
                entity.getCreatedAt().toString(),
                entity.getTrippedMetric(),
                entity.getCurrentWindowValue(),
                entity.getCalculatedRobustZScore()
        );
    }

    public static IncidentResponse from(IncidentEntity entity, AiVerdictEntity verdict) {
        return new IncidentResponse(
                entity.getIncidentId(),
                entity.getTpp().getClientId(),
                entity.getStatus().name(),
                verdict == null ? null : verdict.getRiskLevel().name(),
                entity.getEventTimestamp().toString(),
                entity.getCreatedAt().toString(),
                entity.getTrippedMetric(),
                entity.getCurrentWindowValue(),
                entity.getCalculatedRobustZScore()
        );
    }
}
