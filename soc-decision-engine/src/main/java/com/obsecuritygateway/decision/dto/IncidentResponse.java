package com.obsecuritygateway.decision.dto;

import com.obsecuritygateway.decision.entity.IncidentEntity;

import java.math.BigDecimal;

public record IncidentResponse(
        String incidentId,
        String tppId,
        String status,
        String eventTimestamp,
        String trippedMetric,
        BigDecimal currentWindowValue,
        BigDecimal robustZScore
) {

    public static IncidentResponse from(IncidentEntity entity) {
        return new IncidentResponse(
                entity.getIncidentId(),
                entity.getTpp().getClientId(),
                entity.getStatus().name(),
                entity.getEventTimestamp().toString(),
                entity.getTrippedMetric(),
                entity.getCurrentWindowValue(),
                entity.getCalculatedRobustZScore()
        );
    }
}
