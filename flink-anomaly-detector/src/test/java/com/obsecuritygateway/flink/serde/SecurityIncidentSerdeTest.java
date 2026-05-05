package com.obsecuritygateway.flink.serde;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.flink.model.SecurityIncidentEvent;
import com.obsecuritygateway.flink.model.WindowMetricEvent;
import com.obsecuritygateway.flink.service.AnomalyDecisionEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityIncidentSerdeTest {

    private final ObjectMapper objectMapper = JsonMapper.create();

    @Test
    void serializesIncidentContractInSnakeCase() throws Exception {
        SecurityIncidentEvent incident = new SecurityIncidentEvent();
        incident.setIncidentId("incident-1");
        incident.setTppId("client_A");
        incident.setTimestamp("2026-05-05T10:05:00Z");
        incident.setWindowStart("2026-05-05T10:00:00Z");
        incident.setWindowEnd("2026-05-05T10:05:00Z");
        incident.setTrippedMetric(WindowMetricEvent.UNIQUE_ACCOUNT_IDS_COUNT);
        incident.setBaselineMedian(13.0);
        incident.setBaselineMad(1.0);
        incident.setCurrentWindowValue(89.0);
        incident.setCalculatedRobustZScore(51.26);
        incident.setThreshold(3.5);
        incident.setAlgorithm(AnomalyDecisionEngine.ALGORITHM);
        incident.setHistoryWindowsCount(12);
        incident.setRecentEndpointsAccessed(new String[]{"/api/v1/accounts/102"});

        JsonNode json = objectMapper.readTree(new JsonSerializationSchema<SecurityIncidentEvent>().serialize(incident));

        assertEquals("incident-1", json.get("incident_id").asText());
        assertEquals("client_A", json.get("tpp_id").asText());
        assertEquals("Unique_Account_IDs_Count", json.get("tripped_metric").asText());
        assertEquals(13.0, json.get("baseline_median").asDouble());
        assertEquals(1.0, json.get("baseline_mad").asDouble());
        assertEquals(89.0, json.get("current_window_value").asDouble());
        assertEquals(51.26, json.get("calculated_robust_z_score").asDouble());
        assertEquals(3.5, json.get("threshold").asDouble());
        assertEquals("ROBUST_Z_SCORE_MEDIAN_MAD", json.get("algorithm").asText());
        assertTrue(json.get("recent_endpoints_accessed").isArray());
    }
}
