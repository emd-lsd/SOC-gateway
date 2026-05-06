package com.obsecuritygateway.decision.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incidents")
public class IncidentEntity {

    @Id
    private UUID id;

    @Column(name = "incident_id", nullable = false, unique = true)
    private String incidentId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "tpp_id")
    private TppRegistryEntity tpp;

    @OneToOne(mappedBy = "incident", fetch = FetchType.LAZY)
    private AiVerdictEntity aiVerdict;

    @Column(name = "event_timestamp", nullable = false)
    private Instant eventTimestamp;

    @Column(name = "window_start")
    private Instant windowStart;

    @Column(name = "window_end")
    private Instant windowEnd;

    @Column(name = "tripped_metric", nullable = false, length = 100)
    private String trippedMetric;

    @Column(name = "baseline_median", precision = 10, scale = 4)
    private BigDecimal baselineMedian;

    @Column(name = "baseline_mad", precision = 10, scale = 4)
    private BigDecimal baselineMad;

    @Column(name = "current_window_value", precision = 10, scale = 4)
    private BigDecimal currentWindowValue;

    @Column(name = "calculated_robust_z_score", precision = 10, scale = 4)
    private BigDecimal calculatedRobustZScore;

    @Column(precision = 10, scale = 4)
    private BigDecimal threshold;

    @Column(length = 100)
    private String algorithm;

    @Column(name = "history_windows_count")
    private Integer historyWindowsCount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "recent_endpoints_accessed", columnDefinition = "jsonb")
    private JsonNode recentEndpointsAccessed;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_incident", nullable = false, columnDefinition = "jsonb")
    private JsonNode rawIncident;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private IncidentStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    public TppRegistryEntity getTpp() {
        return tpp;
    }

    public void setTpp(TppRegistryEntity tpp) {
        this.tpp = tpp;
    }

    public AiVerdictEntity getAiVerdict() {
        return aiVerdict;
    }

    public void setAiVerdict(AiVerdictEntity aiVerdict) {
        this.aiVerdict = aiVerdict;
    }

    public Instant getEventTimestamp() {
        return eventTimestamp;
    }

    public void setEventTimestamp(Instant eventTimestamp) {
        this.eventTimestamp = eventTimestamp;
    }

    public Instant getWindowStart() {
        return windowStart;
    }

    public void setWindowStart(Instant windowStart) {
        this.windowStart = windowStart;
    }

    public Instant getWindowEnd() {
        return windowEnd;
    }

    public void setWindowEnd(Instant windowEnd) {
        this.windowEnd = windowEnd;
    }

    public String getTrippedMetric() {
        return trippedMetric;
    }

    public void setTrippedMetric(String trippedMetric) {
        this.trippedMetric = trippedMetric;
    }

    public BigDecimal getBaselineMedian() {
        return baselineMedian;
    }

    public void setBaselineMedian(BigDecimal baselineMedian) {
        this.baselineMedian = baselineMedian;
    }

    public BigDecimal getBaselineMad() {
        return baselineMad;
    }

    public void setBaselineMad(BigDecimal baselineMad) {
        this.baselineMad = baselineMad;
    }

    public BigDecimal getCurrentWindowValue() {
        return currentWindowValue;
    }

    public void setCurrentWindowValue(BigDecimal currentWindowValue) {
        this.currentWindowValue = currentWindowValue;
    }

    public BigDecimal getCalculatedRobustZScore() {
        return calculatedRobustZScore;
    }

    public void setCalculatedRobustZScore(BigDecimal calculatedRobustZScore) {
        this.calculatedRobustZScore = calculatedRobustZScore;
    }

    public BigDecimal getThreshold() {
        return threshold;
    }

    public void setThreshold(BigDecimal threshold) {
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

    public JsonNode getRecentEndpointsAccessed() {
        return recentEndpointsAccessed;
    }

    public void setRecentEndpointsAccessed(JsonNode recentEndpointsAccessed) {
        this.recentEndpointsAccessed = recentEndpointsAccessed;
    }

    public JsonNode getRawIncident() {
        return rawIncident;
    }

    public void setRawIncident(JsonNode rawIncident) {
        this.rawIncident = rawIncident;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
