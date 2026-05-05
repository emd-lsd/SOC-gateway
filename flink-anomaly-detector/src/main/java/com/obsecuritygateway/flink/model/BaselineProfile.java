package com.obsecuritygateway.flink.model;

import java.io.Serializable;

public class BaselineProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    private double currentMedianAccountIds;
    private double currentMadAccountIds;

    public BaselineProfile() {
    }

    public BaselineProfile(double currentMedianAccountIds, double currentMadAccountIds) {
        this.currentMedianAccountIds = currentMedianAccountIds;
        this.currentMadAccountIds = currentMadAccountIds;
    }

    public double getCurrentMedianAccountIds() {
        return currentMedianAccountIds;
    }

    public void setCurrentMedianAccountIds(double currentMedianAccountIds) {
        this.currentMedianAccountIds = currentMedianAccountIds;
    }

    public double getCurrentMadAccountIds() {
        return currentMadAccountIds;
    }

    public void setCurrentMadAccountIds(double currentMadAccountIds) {
        this.currentMadAccountIds = currentMadAccountIds;
    }
}
