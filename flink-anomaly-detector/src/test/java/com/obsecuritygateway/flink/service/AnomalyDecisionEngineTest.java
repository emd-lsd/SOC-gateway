package com.obsecuritygateway.flink.service;

import com.obsecuritygateway.flink.model.SecurityIncidentEvent;
import com.obsecuritygateway.flink.model.TppProfileState;
import com.obsecuritygateway.flink.model.WindowMetricEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnomalyDecisionEngineTest {

    @Test
    void coldStartOnlyUpdatesProfile() {
        AnomalyDecisionEngine engine = new AnomalyDecisionEngine(5, 3, 3.5, 10.0);
        TppProfileState profile = new TppProfileState("client_A");

        Optional<SecurityIncidentEvent> incident = engine.evaluate(profile, metric(12.0));

        assertTrue(incident.isEmpty());
        assertArrayEquals(new double[]{12.0}, profile.getUniqueAccountIdWindows());
    }

    @Test
    void normalWindowUpdatesRingBuffer() {
        AnomalyDecisionEngine engine = new AnomalyDecisionEngine(5, 3, 3.5, 10.0);
        TppProfileState profile = profileWithHistory(12.0, 13.0, 14.0);

        Optional<SecurityIncidentEvent> incident = engine.evaluate(profile, metric(13.0));

        assertTrue(incident.isEmpty());
        assertArrayEquals(new double[]{12.0, 13.0, 14.0, 13.0}, profile.getUniqueAccountIdWindows());
        assertEquals(13.0, profile.getBaselineProfile().getCurrentMedianAccountIds());
    }

    @Test
    void anomalyCreatesIncidentAndDoesNotPoisonHistory() {
        AnomalyDecisionEngine engine = new AnomalyDecisionEngine(5, 3, 3.5, 10.0);
        TppProfileState profile = profileWithHistory(12.0, 13.0, 14.0, 13.0, 15.0);

        Optional<SecurityIncidentEvent> incident = engine.evaluate(profile, metric(89.0));

        assertTrue(incident.isPresent());
        assertArrayEquals(new double[]{12.0, 13.0, 14.0, 13.0, 15.0}, profile.getUniqueAccountIdWindows());
        assertEquals("client_A", incident.orElseThrow().getTppId());
        assertEquals(WindowMetricEvent.UNIQUE_ACCOUNT_IDS_COUNT, incident.orElseThrow().getTrippedMetric());
        assertTrue(incident.orElseThrow().getCalculatedRobustZScore() > 3.5);
    }

    @Test
    void trafficDropDoesNotCreateBolaIncident() {
        AnomalyDecisionEngine engine = new AnomalyDecisionEngine(5, 3, 3.5, 10.0);
        TppProfileState profile = profileWithHistory(80.0, 82.0, 81.0, 83.0, 80.0);

        assertFalse(engine.evaluate(profile, metric(10.0)).isPresent());
    }

    private TppProfileState profileWithHistory(Double... values) {
        TppProfileState profile = new TppProfileState("client_A");
        profile.setUniqueAccountIdWindows(Arrays.stream(values).mapToDouble(Double::doubleValue).toArray());
        profile.recomputeBaseline();
        return profile;
    }

    private WindowMetricEvent metric(double value) {
        return new WindowMetricEvent(
                "client_A",
                Instant.parse("2026-05-05T10:00:00Z").toEpochMilli(),
                Instant.parse("2026-05-05T10:05:00Z").toEpochMilli(),
                WindowMetricEvent.UNIQUE_ACCOUNT_IDS_COUNT,
                value,
                new String[]{"/api/v1/accounts/1", "/api/v1/accounts/2"},
                Math.round(value)
        );
    }
}
