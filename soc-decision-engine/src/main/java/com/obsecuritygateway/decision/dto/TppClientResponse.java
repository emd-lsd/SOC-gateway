package com.obsecuritygateway.decision.dto;

import com.obsecuritygateway.decision.entity.AutomatedResponseEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import com.obsecuritygateway.decision.enums.TppStatus;

public record TppClientResponse(
        String clientId,
        String orgName,
        String status,
        String registeredAt,
        String updatedAt,
        long incidentCount,
        String lastIncidentAt,
        String activeBlockExpiresAt,
        boolean currentlyBlocked,
        Long currentBlockTtlSeconds
) {

    public static TppClientResponse from(TppRegistryEntity tpp,
                                         long incidentCount,
                                         IncidentEntity lastIncident,
                                         AutomatedResponseEntity lastResponse,
                                         boolean currentlyBlocked,
                                         Long currentBlockTtlSeconds) {
        return new TppClientResponse(
                tpp.getClientId(),
                tpp.getOrgName(),
                effectiveStatus(tpp, currentlyBlocked),
                tpp.getRegisteredAt() == null ? null : tpp.getRegisteredAt().toString(),
                tpp.getUpdatedAt() == null ? null : tpp.getUpdatedAt().toString(),
                incidentCount,
                lastIncident == null || lastIncident.getCreatedAt() == null ? null : lastIncident.getCreatedAt().toString(),
                currentlyBlocked && lastResponse != null && lastResponse.getExpiresAt() != null ? lastResponse.getExpiresAt().toString() : null,
                currentlyBlocked,
                currentBlockTtlSeconds
        );
    }

    private static String effectiveStatus(TppRegistryEntity tpp, boolean currentlyBlocked) {
        if (currentlyBlocked) {
            return TppStatus.BLOCKED.name();
        }
        return tpp.getStatus() == TppStatus.BLOCKED ? TppStatus.ACTIVE.name() : tpp.getStatus().name();
    }
}
