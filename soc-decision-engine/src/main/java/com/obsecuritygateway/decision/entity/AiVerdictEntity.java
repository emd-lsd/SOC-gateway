package com.obsecuritygateway.decision.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.RiskLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_verdicts")
public class AiVerdictEntity {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id")
    private IncidentEntity incident;

    @Column(nullable = false, length = 100)
    private String provider;

    @Column(nullable = false, length = 150)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 50)
    private RiskLevel riskLevel;

    @Column(name = "confidence_score", nullable = false, precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "attack_type", length = 50)
    private AttackType attackType;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommended_action", nullable = false, length = 50)
    private RecommendedAction recommendedAction;

    @Column(name = "block_ttl_seconds")
    private Integer blockTtlSeconds;

    @Column(name = "reasoning_text")
    private String reasoningText;

    @Column(name = "reasoning_summary")
    private String reasoningSummary;

    @Column(name = "operator_note")
    private String operatorNote;

    @Column(name = "raw_prompt")
    private String rawPrompt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "structured_output", nullable = false, columnDefinition = "jsonb")
    private JsonNode structuredOutput;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_response", columnDefinition = "jsonb")
    private JsonNode rawResponse;

    @Column(name = "is_processed_by_soc", nullable = false)
    private boolean processedBySoc;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public IncidentEntity getIncident() {
        return incident;
    }

    public void setIncident(IncidentEntity incident) {
        this.incident = incident;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public BigDecimal getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(BigDecimal confidenceScore) {
        this.confidenceScore = confidenceScore;
    }

    public AttackType getAttackType() {
        return attackType;
    }

    public void setAttackType(AttackType attackType) {
        this.attackType = attackType;
    }

    public RecommendedAction getRecommendedAction() {
        return recommendedAction;
    }

    public void setRecommendedAction(RecommendedAction recommendedAction) {
        this.recommendedAction = recommendedAction;
    }

    public Integer getBlockTtlSeconds() {
        return blockTtlSeconds;
    }

    public void setBlockTtlSeconds(Integer blockTtlSeconds) {
        this.blockTtlSeconds = blockTtlSeconds;
    }

    public String getReasoningText() {
        return reasoningText;
    }

    public void setReasoningText(String reasoningText) {
        this.reasoningText = reasoningText;
    }

    public String getReasoningSummary() {
        return reasoningSummary;
    }

    public void setReasoningSummary(String reasoningSummary) {
        this.reasoningSummary = reasoningSummary;
    }

    public String getOperatorNote() {
        return operatorNote;
    }

    public void setOperatorNote(String operatorNote) {
        this.operatorNote = operatorNote;
    }

    public String getRawPrompt() {
        return rawPrompt;
    }

    public void setRawPrompt(String rawPrompt) {
        this.rawPrompt = rawPrompt;
    }

    public JsonNode getStructuredOutput() {
        return structuredOutput;
    }

    public void setStructuredOutput(JsonNode structuredOutput) {
        this.structuredOutput = structuredOutput;
    }

    public JsonNode getRawResponse() {
        return rawResponse;
    }

    public void setRawResponse(JsonNode rawResponse) {
        this.rawResponse = rawResponse;
    }

    public boolean isProcessedBySoc() {
        return processedBySoc;
    }

    public void setProcessedBySoc(boolean processedBySoc) {
        this.processedBySoc = processedBySoc;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
