package com.obsecuritygateway.decision.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.obsecuritygateway.decision.enums.AttackType;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.RiskLevel;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AiVerdictResponse {

    @JsonProperty("risk_level")
    private RiskLevel riskLevel;
    @JsonProperty("confidence_score")
    private double confidenceScore;
    @JsonProperty("attack_type")
    private AttackType attackType;
    @JsonProperty("recommended_action")
    private RecommendedAction recommendedAction;
    @JsonProperty("block_ttl_seconds")
    private int blockTtlSeconds;
    @JsonProperty("reasoning_text")
    private String reasoningText;
    @JsonProperty("reasoning_summary")
    private String reasoningSummary;
    @JsonProperty("operator_note")
    private String operatorNote;

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public double getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(double confidenceScore) {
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

    public int getBlockTtlSeconds() {
        return blockTtlSeconds;
    }

    public void setBlockTtlSeconds(int blockTtlSeconds) {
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
}
