package com.obsecuritygateway.flink.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;
import java.util.Arrays;

public class SecurityIncidentEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("incident_id")
    private String incidentId;

    @JsonProperty("tpp_id")
    private String tppId;

    @JsonProperty("timestamp")
    private String timestamp;

    @JsonProperty("window_start")
    private String windowStart;

    @JsonProperty("window_end")
    private String windowEnd;

    @JsonProperty("tripped_metric")
    private String trippedMetric;

    @JsonProperty("baseline_median")
    private double baselineMedian;

    @JsonProperty("baseline_mad")
    private double baselineMad;

    @JsonProperty("current_window_value")
    private double currentWindowValue;

    @JsonProperty("calculated_robust_z_score")
    private double calculatedRobustZScore;

    @JsonProperty("threshold")
    private double threshold;

    @JsonProperty("algorithm")
    private String algorithm;

    @JsonProperty("history_windows_count")
    private int historyWindowsCount;

    @JsonProperty("recent_endpoints_accessed")
    private String[] recentEndpointsAccessed = new String[0];

    public SecurityIncidentEvent() {
    }

    public String getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    public String getTppId() {
        return tppId;
    }

    public void setTppId(String tppId) {
        this.tppId = tppId;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getWindowStart() {
        return windowStart;
    }

    public void setWindowStart(String windowStart) {
        this.windowStart = windowStart;
    }

    public String getWindowEnd() {
        return windowEnd;
    }

    public void setWindowEnd(String windowEnd) {
        this.windowEnd = windowEnd;
    }

    public String getTrippedMetric() {
        return trippedMetric;
    }

    public void setTrippedMetric(String trippedMetric) {
        this.trippedMetric = trippedMetric;
    }

    public double getBaselineMedian() {
        return baselineMedian;
    }

    public void setBaselineMedian(double baselineMedian) {
        this.baselineMedian = baselineMedian;
    }

    public double getBaselineMad() {
        return baselineMad;
    }

    public void setBaselineMad(double baselineMad) {
        this.baselineMad = baselineMad;
    }

    public double getCurrentWindowValue() {
        return currentWindowValue;
    }

    public void setCurrentWindowValue(double currentWindowValue) {
        this.currentWindowValue = currentWindowValue;
    }

    public double getCalculatedRobustZScore() {
        return calculatedRobustZScore;
    }

    public void setCalculatedRobustZScore(double calculatedRobustZScore) {
        this.calculatedRobustZScore = calculatedRobustZScore;
    }

    public double getThreshold() {
        return threshold;
    }

    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public int getHistoryWindowsCount() {
        return historyWindowsCount;
    }

    public void setHistoryWindowsCount(int historyWindowsCount) {
        this.historyWindowsCount = historyWindowsCount;
    }

    public String[] getRecentEndpointsAccessed() {
        return recentEndpointsAccessed;
    }

    public void setRecentEndpointsAccessed(String[] recentEndpointsAccessed) {
        this.recentEndpointsAccessed = Arrays.copyOf(recentEndpointsAccessed, recentEndpointsAccessed.length);
    }
}
