package com.obsecuritygateway.flink.service;

import java.io.Serializable;

public class RobustZScoreResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private final double median;
    private final double mad;
    private final double score;
    private final boolean anomaly;
    private final boolean fallbackUsed;

    public RobustZScoreResult(double median, double mad, double score, boolean anomaly, boolean fallbackUsed) {
        this.median = median;
        this.mad = mad;
        this.score = score;
        this.anomaly = anomaly;
        this.fallbackUsed = fallbackUsed;
    }

    public double getMedian() {
        return median;
    }

    public double getMad() {
        return mad;
    }

    public double getScore() {
        return score;
    }

    public boolean isAnomaly() {
        return anomaly;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }
}
