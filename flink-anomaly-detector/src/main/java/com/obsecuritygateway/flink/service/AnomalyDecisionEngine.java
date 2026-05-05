package com.obsecuritygateway.flink.service;

import com.obsecuritygateway.flink.model.SecurityIncidentEvent;
import com.obsecuritygateway.flink.model.TppProfileState;
import com.obsecuritygateway.flink.model.WindowMetricEvent;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public class AnomalyDecisionEngine implements Serializable {

    public static final String ALGORITHM = "ROBUST_Z_SCORE_MEDIAN_MAD";

    private static final long serialVersionUID = 1L;

    private final RobustZScoreCalculator calculator;
    private final int historyCapacity;
    private final int minHistoryWindows;
    private final double threshold;
    private final double minAbsoluteIncrease;

    public AnomalyDecisionEngine(int historyCapacity, int minHistoryWindows, double threshold, double minAbsoluteIncrease) {
        this.calculator = new RobustZScoreCalculator();
        this.historyCapacity = historyCapacity;
        this.minHistoryWindows = minHistoryWindows;
        this.threshold = threshold;
        this.minAbsoluteIncrease = minAbsoluteIncrease;
    }

    public Optional<SecurityIncidentEvent> evaluate(TppProfileState profile, WindowMetricEvent metric) {
        if (profile.historySize() < minHistoryWindows) {
            profile.addNormalWindow(metric.getMetricValue(), historyCapacity, metric.getWindowEndEpochMillis());
            return Optional.empty();
        }

        RobustZScoreResult result = calculator.evaluate(
                profile.historyAsList(),
                metric.getMetricValue(),
                threshold,
                minAbsoluteIncrease
        );

        if (!result.isAnomaly()) {
            profile.addNormalWindow(metric.getMetricValue(), historyCapacity, metric.getWindowEndEpochMillis());
            return Optional.empty();
        }

        profile.touch(metric.getWindowEndEpochMillis());
        return Optional.of(toIncident(profile, metric, result));
    }

    private SecurityIncidentEvent toIncident(TppProfileState profile, WindowMetricEvent metric, RobustZScoreResult result) {
        SecurityIncidentEvent incident = new SecurityIncidentEvent();
        incident.setIncidentId(deterministicIncidentId(metric));
        incident.setTppId(metric.getTppId());
        incident.setTimestamp(Instant.ofEpochMilli(metric.getWindowEndEpochMillis()).toString());
        incident.setWindowStart(Instant.ofEpochMilli(metric.getWindowStartEpochMillis()).toString());
        incident.setWindowEnd(Instant.ofEpochMilli(metric.getWindowEndEpochMillis()).toString());
        incident.setTrippedMetric(metric.getMetricName());
        incident.setBaselineMedian(result.getMedian());
        incident.setBaselineMad(result.getMad());
        incident.setCurrentWindowValue(metric.getMetricValue());
        incident.setCalculatedRobustZScore(result.getScore());
        incident.setThreshold(threshold);
        incident.setAlgorithm(ALGORITHM);
        incident.setHistoryWindowsCount(profile.historySize());
        incident.setRecentEndpointsAccessed(metric.getRecentEndpointsAccessed());
        return incident;
    }

    private String deterministicIncidentId(WindowMetricEvent metric) {
        String source = metric.getTppId()
                + "|" + metric.getMetricName()
                + "|" + metric.getWindowStartEpochMillis()
                + "|" + metric.getWindowEndEpochMillis();
        return UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
