package com.obsecuritygateway.flink.model;

import com.obsecuritygateway.flink.service.RobustZScoreCalculator;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TppProfileState implements Serializable {

    private static final long serialVersionUID = 1L;

    private String tppId;
    private long lastUpdatedTs;
    private double[] uniqueAccountIdWindows = new double[0];
    private BaselineProfile baselineProfile = new BaselineProfile();

    public TppProfileState() {
    }

    public TppProfileState(String tppId) {
        this.tppId = tppId;
    }

    public void addNormalWindow(double value, int capacity, long updatedAtEpochMillis) {
        if (uniqueAccountIdWindows.length < capacity) {
            double[] expanded = Arrays.copyOf(uniqueAccountIdWindows, uniqueAccountIdWindows.length + 1);
            expanded[expanded.length - 1] = value;
            uniqueAccountIdWindows = expanded;
        } else {
            System.arraycopy(uniqueAccountIdWindows, 1, uniqueAccountIdWindows, 0, uniqueAccountIdWindows.length - 1);
            uniqueAccountIdWindows[uniqueAccountIdWindows.length - 1] = value;
        }
        lastUpdatedTs = updatedAtEpochMillis;
        recomputeBaseline();
    }

    public void touch(long updatedAtEpochMillis) {
        lastUpdatedTs = updatedAtEpochMillis;
    }

    public void recomputeBaseline() {
        if (uniqueAccountIdWindows.length == 0) {
            baselineProfile = new BaselineProfile(0.0, 0.0);
            return;
        }

        List<Double> history = historyAsList();
        double median = RobustZScoreCalculator.median(history);
        double mad = RobustZScoreCalculator.mad(history, median);
        baselineProfile = new BaselineProfile(median, mad);
    }

    public List<Double> historyAsList() {
        List<Double> history = new ArrayList<>(uniqueAccountIdWindows.length);
        for (double value : uniqueAccountIdWindows) {
            history.add(value);
        }
        return history;
    }

    public int historySize() {
        return uniqueAccountIdWindows.length;
    }

    public String getTppId() {
        return tppId;
    }

    public void setTppId(String tppId) {
        this.tppId = tppId;
    }

    public long getLastUpdatedTs() {
        return lastUpdatedTs;
    }

    public void setLastUpdatedTs(long lastUpdatedTs) {
        this.lastUpdatedTs = lastUpdatedTs;
    }

    public double[] getUniqueAccountIdWindows() {
        return uniqueAccountIdWindows;
    }

    public void setUniqueAccountIdWindows(double[] uniqueAccountIdWindows) {
        this.uniqueAccountIdWindows = Arrays.copyOf(uniqueAccountIdWindows, uniqueAccountIdWindows.length);
    }

    public BaselineProfile getBaselineProfile() {
        return baselineProfile;
    }

    public void setBaselineProfile(BaselineProfile baselineProfile) {
        this.baselineProfile = baselineProfile;
    }
}
