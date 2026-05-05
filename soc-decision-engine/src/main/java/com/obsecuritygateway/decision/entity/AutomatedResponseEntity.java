package com.obsecuritygateway.decision.entity;

import com.obsecuritygateway.decision.enums.ResponseAction;
import com.obsecuritygateway.decision.enums.ResponseSource;
import com.obsecuritygateway.decision.enums.ResponseStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "automated_responses")
public class AutomatedResponseEntity {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id")
    private IncidentEntity incident;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_taken", nullable = false, length = 50)
    private ResponseAction actionTaken;

    @Column(name = "redis_key")
    private String redisKey;

    @Column(name = "block_ttl_sec")
    private Integer blockTtlSec;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ResponseSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ResponseStatus status;

    private String reason;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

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

    public ResponseAction getActionTaken() {
        return actionTaken;
    }

    public void setActionTaken(ResponseAction actionTaken) {
        this.actionTaken = actionTaken;
    }

    public String getRedisKey() {
        return redisKey;
    }

    public void setRedisKey(String redisKey) {
        this.redisKey = redisKey;
    }

    public Integer getBlockTtlSec() {
        return blockTtlSec;
    }

    public void setBlockTtlSec(Integer blockTtlSec) {
        this.blockTtlSec = blockTtlSec;
    }

    public ResponseSource getSource() {
        return source;
    }

    public void setSource(ResponseSource source) {
        this.source = source;
    }

    public ResponseStatus getStatus() {
        return status;
    }

    public void setStatus(ResponseStatus status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }

    public void setExecutedAt(Instant executedAt) {
        this.executedAt = executedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
