package com.obsecuritygateway.decision.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "tpp_historical_profiles")
public class TppHistoricalProfileEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tpp_id")
    private TppRegistryEntity tpp;

    @Column(name = "profile_date", nullable = false)
    private LocalDate profileDate;

    @Column(name = "metric_name", nullable = false, length = 100)
    private String metricName;

    @Column(name = "agg_median", precision = 10, scale = 4)
    private BigDecimal aggMedian;

    @Column(name = "agg_mad", precision = 10, scale = 4)
    private BigDecimal aggMad;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public TppRegistryEntity getTpp() {
        return tpp;
    }

    public void setTpp(TppRegistryEntity tpp) {
        this.tpp = tpp;
    }

    public LocalDate getProfileDate() {
        return profileDate;
    }

    public void setProfileDate(LocalDate profileDate) {
        this.profileDate = profileDate;
    }

    public String getMetricName() {
        return metricName;
    }

    public void setMetricName(String metricName) {
        this.metricName = metricName;
    }

    public BigDecimal getAggMedian() {
        return aggMedian;
    }

    public void setAggMedian(BigDecimal aggMedian) {
        this.aggMedian = aggMedian;
    }

    public BigDecimal getAggMad() {
        return aggMad;
    }

    public void setAggMad(BigDecimal aggMad) {
        this.aggMad = aggMad;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
