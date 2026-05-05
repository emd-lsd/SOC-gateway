package com.obsecuritygateway.decision.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SecurityIncidentEvent {

    @JsonProperty("incident_id")
    private String incidentId;
    @JsonProperty("tpp_id")
    private String tppId;
    private String timestamp;
    @JsonProperty("window_start")
    private String windowStart;
    @JsonProperty("window_end")
    private String windowEnd;
    @JsonProperty("tripped_metric")
    private String trippedMetric;
    @JsonProperty("baseline_median")
    private Double baselineMedian;
    @JsonProperty("baseline_mad")
    private Double baselineMad;
    @JsonProperty("current_window_value")
    private Double currentWindowValue;
    @JsonProperty("calculated_robust_z_score")
    private Double calculatedRobustZScore;
    private Double threshold;
    private String algorithm;
    @JsonProperty("history_windows_count")
    private Integer historyWindowsCount;
    @JsonProperty("recent_endpoints_accessed")
    private List<String> recentEndpointsAccessed = new ArrayList<>();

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

    public Double getBaselineMedian() {
        return baselineMedian;
    }

    public void setBaselineMedian(Double baselineMedian) {
        this.baselineMedian = baselineMedian;
    }

    public Double getBaselineMad() {
        return baselineMad;
    }

    public void setBaselineMad(Double baselineMad) {
        this.baselineMad = baselineMad;
    }

    public Double getCurrentWindowValue() {
        return currentWindowValue;
    }

    public void setCurrentWindowValue(Double currentWindowValue) {
        this.currentWindowValue = currentWindowValue;
    }

    public Double getCalculatedRobustZScore() {
        return calculatedRobustZScore;
    }

    public void setCalculatedRobustZScore(Double calculatedRobustZScore) {
        this.calculatedRobustZScore = calculatedRobustZScore;
    }

    public Double getThreshold() {
        return threshold;
    }

    public void setThreshold(Double threshold) {
        this.threshold = threshold;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public Integer getHistoryWindowsCount() {
        return historyWindowsCount;
    }

    public void setHistoryWindowsCount(Integer historyWindowsCount) {
        this.historyWindowsCount = historyWindowsCount;
    }

    public List<String> getRecentEndpointsAccessed() {
        return recentEndpointsAccessed;
    }

    public void setRecentEndpointsAccessed(List<String> recentEndpointsAccessed) {
        this.recentEndpointsAccessed = recentEndpointsAccessed == null ? new ArrayList<>() : recentEndpointsAccessed;
    }
}
