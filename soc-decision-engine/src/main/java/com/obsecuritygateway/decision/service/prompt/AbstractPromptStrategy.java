package com.obsecuritygateway.decision.service.prompt;

import com.fasterxml.jackson.databind.JsonNode;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;

import java.util.ArrayList;
import java.util.List;

abstract class AbstractPromptStrategy implements PromptStrategy {

    protected IncidentPromptContext baseContext(IncidentEntity incident, AttackType attackType, String instruction) {
        IncidentPromptContext context = new IncidentPromptContext();
        context.setIncidentId(incident.getIncidentId());
        context.setTppId(incident.getTpp().getClientId());
        context.setAttackType(attackType);
        context.setTrippedMetric(incident.getTrippedMetric());
        context.setBaselineMedian(incident.getBaselineMedian());
        context.setBaselineMad(incident.getBaselineMad());
        context.setCurrentWindowValue(incident.getCurrentWindowValue());
        context.setRobustZScore(incident.getCalculatedRobustZScore());
        context.setThreshold(incident.getThreshold());
        context.setRecentEndpointsAccessed(toStringList(incident.getRecentEndpointsAccessed()));
        context.setInstruction(instruction);
        return context;
    }

    protected String renderPrompt(IncidentPromptContext context, String outputSchema) {
        return """
                You are a senior Open Banking API security analyst.
                Analyze the anomaly context and return only valid JSON matching the schema.
                Do not include markdown. Do not invent fields.
                Language requirements:
                - Keep enum/code fields in English exactly as specified by the schema: risk_level, attack_type, recommended_action.
                - Return all human-readable explanation fields in Russian: reasoning_text, reasoning_summary, operator_note.
                - Write reasoning_summary as a short SOC operator friendly Russian sentence.
                - Write operator_note as a practical Russian recommendation for the SOC operator.

                Task instruction:
                %s

                Incident context:
                {
                  "incident_id": "%s",
                  "tpp_id": "%s",
                  "attack_type": "%s",
                  "tripped_metric": "%s",
                  "baseline_median": %s,
                  "baseline_mad": %s,
                  "current_window_value": %s,
                  "calculated_robust_z_score": %s,
                  "threshold": %s,
                  "recent_endpoints_accessed": %s
                }

                Output schema:
                %s
                """.formatted(
                context.getInstruction(),
                context.getIncidentId(),
                context.getTppId(),
                context.getAttackType(),
                context.getTrippedMetric(),
                context.getBaselineMedian(),
                context.getBaselineMad(),
                context.getCurrentWindowValue(),
                context.getRobustZScore(),
                context.getThreshold(),
                context.getRecentEndpointsAccessed(),
                outputSchema
        );
    }

    private List<String> toStringList(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return values;
        }
        node.forEach(value -> values.add(value.asText()));
        return values;
    }
}
