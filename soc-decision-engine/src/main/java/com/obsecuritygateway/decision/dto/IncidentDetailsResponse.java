package com.obsecuritygateway.decision.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.AutomatedResponseEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;

import java.math.BigDecimal;

public record IncidentDetailsResponse(
        IncidentBlock incident,
        VerdictBlock verdict,
        AutomatedResponseBlock response,
        boolean tppCurrentlyBlocked,
        Long tppBlockTtlSeconds
) {

    public static IncidentDetailsResponse from(IncidentEntity incident, AiVerdictEntity verdict, AutomatedResponseEntity response) {
        return from(incident, verdict, response, false, null);
    }

    public static IncidentDetailsResponse from(IncidentEntity incident, AiVerdictEntity verdict, AutomatedResponseEntity response, boolean tppCurrentlyBlocked, Long tppBlockTtlSeconds) {
        return new IncidentDetailsResponse(
                IncidentBlock.from(incident),
                verdict == null ? null : VerdictBlock.from(verdict),
                response == null ? null : AutomatedResponseBlock.from(response),
                tppCurrentlyBlocked,
                tppBlockTtlSeconds
        );
    }

    public record IncidentBlock(
            String incidentId,
            String tppId,
            String status,
            String eventTimestamp,
            String windowStart,
            String windowEnd,
            String trippedMetric,
            BigDecimal baselineMedian,
            BigDecimal baselineMad,
            BigDecimal currentWindowValue,
            BigDecimal robustZScore,
            BigDecimal threshold,
            String algorithm,
            Integer historyWindowsCount,
            JsonNode recentEndpointsAccessed,
            JsonNode rawIncident
    ) {

        private static IncidentBlock from(IncidentEntity entity) {
            return new IncidentBlock(
                    entity.getIncidentId(),
                    entity.getTpp().getClientId(),
                    entity.getStatus().name(),
                    entity.getEventTimestamp() == null ? null : entity.getEventTimestamp().toString(),
                    entity.getWindowStart() == null ? null : entity.getWindowStart().toString(),
                    entity.getWindowEnd() == null ? null : entity.getWindowEnd().toString(),
                    entity.getTrippedMetric(),
                    entity.getBaselineMedian(),
                    entity.getBaselineMad(),
                    entity.getCurrentWindowValue(),
                    entity.getCalculatedRobustZScore(),
                    entity.getThreshold(),
                    entity.getAlgorithm(),
                    entity.getHistoryWindowsCount(),
                    entity.getRecentEndpointsAccessed(),
                    entity.getRawIncident()
            );
        }
    }

    public record VerdictBlock(
            String provider,
            String model,
            String riskLevel,
            BigDecimal confidenceScore,
            String attackType,
            String recommendedAction,
            Integer blockTtlSeconds,
            String reasoningText,
            String reasoningSummary,
            String operatorNote,
            JsonNode structuredOutput,
            String createdAt
    ) {

        private static VerdictBlock from(AiVerdictEntity entity) {
            return new VerdictBlock(
                    entity.getProvider(),
                    entity.getModel(),
                    entity.getRiskLevel().name(),
                    entity.getConfidenceScore(),
                    entity.getAttackType() == null ? null : entity.getAttackType().name(),
                    entity.getRecommendedAction().name(),
                    entity.getBlockTtlSeconds(),
                    entity.getReasoningText(),
                    entity.getReasoningSummary(),
                    entity.getOperatorNote(),
                    entity.getStructuredOutput(),
                    entity.getCreatedAt() == null ? null : entity.getCreatedAt().toString()
            );
        }
    }

    public record AutomatedResponseBlock(
            String actionTaken,
            String status,
            String source,
            String redisKey,
            Integer blockTtlSec,
            String reason,
            String executedAt,
            String expiresAt,
            String createdAt
    ) {

        private static AutomatedResponseBlock from(AutomatedResponseEntity entity) {
            return new AutomatedResponseBlock(
                    entity.getActionTaken().name(),
                    entity.getStatus().name(),
                    entity.getSource().name(),
                    entity.getRedisKey(),
                    entity.getBlockTtlSec(),
                    entity.getReason(),
                    entity.getExecutedAt() == null ? null : entity.getExecutedAt().toString(),
                    entity.getExpiresAt() == null ? null : entity.getExpiresAt().toString(),
                    entity.getCreatedAt() == null ? null : entity.getCreatedAt().toString()
            );
        }
    }
}
