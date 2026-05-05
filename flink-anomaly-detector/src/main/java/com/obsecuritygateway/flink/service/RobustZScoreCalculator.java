package com.obsecuritygateway.flink.service;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RobustZScoreCalculator implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final double NORMALIZATION_FACTOR = 0.6745;

    public RobustZScoreResult evaluate(List<Double> history, double currentValue, double threshold, double minAbsoluteIncrease) {
        if (history == null || history.isEmpty()) {
            return new RobustZScoreResult(0.0, 0.0, 0.0, false, false);
        }

        double median = median(history);
        double mad = mad(history, median);
        if (mad == 0.0) {
            double increase = currentValue - median;
            boolean anomaly = increase >= minAbsoluteIncrease;
            double score = anomaly ? threshold + 1.0 : 0.0;
            return new RobustZScoreResult(median, mad, score, anomaly, true);
        }

        double score = NORMALIZATION_FACTOR * (currentValue - median) / mad;
        return new RobustZScoreResult(median, mad, score, score > threshold, false);
    }

    public static double median(List<Double> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Cannot calculate median for empty values");
        }

        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int size = sorted.size();
        int middle = size / 2;

        if (size % 2 == 1) {
            return sorted.get(middle);
        }
        return (sorted.get(middle - 1) + sorted.get(middle)) / 2.0;
    }

    public static double mad(List<Double> values, double median) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Cannot calculate MAD for empty values");
        }

        List<Double> deviations = new ArrayList<>(values.size());
        for (Double value : values) {
            deviations.add(Math.abs(value - median));
        }
        return median(deviations);
    }
}
