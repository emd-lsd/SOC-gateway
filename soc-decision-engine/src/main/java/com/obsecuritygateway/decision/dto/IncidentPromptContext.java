package com.obsecuritygateway.decision.dto;

import com.obsecuritygateway.decision.enums.AttackType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class IncidentPromptContext {

    private String incidentId;
    private String tppId;
    private AttackType attackType;
    private String trippedMetric;
    private BigDecimal baselineMedian;
    private BigDecimal baselineMad;
    private BigDecimal currentWindowValue;
    private BigDecimal robustZScore;
    private BigDecimal threshold;
    private List<String> recentEndpointsAccessed = new ArrayList<>();
    private String instruction;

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

    public AttackType getAttackType() {
        return attackType;
    }

    public void setAttackType(AttackType attackType) {
        this.attackType = attackType;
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

    public BigDecimal getRobustZScore() {
        return robustZScore;
    }

    public void setRobustZScore(BigDecimal robustZScore) {
        this.robustZScore = robustZScore;
    }

    public BigDecimal getThreshold() {
        return threshold;
    }

    public void setThreshold(BigDecimal threshold) {
        this.threshold = threshold;
    }

    public List<String> getRecentEndpointsAccessed() {
        return recentEndpointsAccessed;
    }

    public void setRecentEndpointsAccessed(List<String> recentEndpointsAccessed) {
        this.recentEndpointsAccessed = recentEndpointsAccessed == null ? new ArrayList<>() : recentEndpointsAccessed;
    }

    public String getInstruction() {
        return instruction;
    }

    public void setInstruction(String instruction) {
        this.instruction = instruction;
    }
}
