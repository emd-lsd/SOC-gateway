package com.obsecuritygateway.flink.model;

import java.io.Serializable;
import java.util.Arrays;

public class WindowMetricEvent implements Serializable {

    public static final String UNIQUE_ACCOUNT_IDS_COUNT = "Unique_Account_IDs_Count";

    private static final long serialVersionUID = 1L;

    private String tppId;
    private long windowStartEpochMillis;
    private long windowEndEpochMillis;
    private String metricName;
    private double metricValue;
    private String[] recentEndpointsAccessed = new String[0];
    private long eventsCount;

    public WindowMetricEvent() {
    }

    public WindowMetricEvent(String tppId, long windowStartEpochMillis, long windowEndEpochMillis, String metricName,
                             double metricValue, String[] recentEndpointsAccessed, long eventsCount) {
        this.tppId = tppId;
        this.windowStartEpochMillis = windowStartEpochMillis;
        this.windowEndEpochMillis = windowEndEpochMillis;
        this.metricName = metricName;
        this.metricValue = metricValue;
        this.recentEndpointsAccessed = Arrays.copyOf(recentEndpointsAccessed, recentEndpointsAccessed.length);
        this.eventsCount = eventsCount;
    }

    public String getTppId() {
        return tppId;
    }

    public void setTppId(String tppId) {
        this.tppId = tppId;
    }

    public long getWindowStartEpochMillis() {
        return windowStartEpochMillis;
    }

    public void setWindowStartEpochMillis(long windowStartEpochMillis) {
        this.windowStartEpochMillis = windowStartEpochMillis;
    }

    public long getWindowEndEpochMillis() {
        return windowEndEpochMillis;
    }

    public void setWindowEndEpochMillis(long windowEndEpochMillis) {
        this.windowEndEpochMillis = windowEndEpochMillis;
    }

    public String getMetricName() {
        return metricName;
    }

    public void setMetricName(String metricName) {
        this.metricName = metricName;
    }

    public double getMetricValue() {
        return metricValue;
    }

    public void setMetricValue(double metricValue) {
        this.metricValue = metricValue;
    }

    public String[] getRecentEndpointsAccessed() {
        return recentEndpointsAccessed;
    }

    public void setRecentEndpointsAccessed(String[] recentEndpointsAccessed) {
        this.recentEndpointsAccessed = Arrays.copyOf(recentEndpointsAccessed, recentEndpointsAccessed.length);
    }

    public long getEventsCount() {
        return eventsCount;
    }

    public void setEventsCount(long eventsCount) {
        this.eventsCount = eventsCount;
    }
}
