package com.obsecuritygateway.decision.dto;

public record DashboardSummaryResponse(
        long totalIncidents,
        long activeIncidents,
        long criticalIncidents,
        long blockedTpp,
        String lastIncidentAt,
        String systemStatus
) {
}
