package com.obsecuritygateway.flink.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RobustZScoreCalculatorTest {

    private final RobustZScoreCalculator calculator = new RobustZScoreCalculator();

    @Test
    void medianHandlesOddAndEvenSeries() {
        assertEquals(13.0, RobustZScoreCalculator.median(List.of(12.0, 13.0, 14.0)));
        assertEquals(13.5, RobustZScoreCalculator.median(List.of(12.0, 13.0, 14.0, 15.0)));
    }

    @Test
    void madCalculatesMedianAbsoluteDeviation() {
        double median = RobustZScoreCalculator.median(List.of(12.0, 13.0, 14.0, 15.0, 100.0));

        assertEquals(14.0, median);
        assertEquals(1.0, RobustZScoreCalculator.mad(List.of(12.0, 13.0, 14.0, 15.0, 100.0), median));
    }

    @Test
    void evaluateDetectsPositiveSpike() {
        RobustZScoreResult result = calculator.evaluate(List.of(12.0, 14.0, 13.0, 13.0, 15.0), 89.0, 3.5, 10.0);

        assertTrue(result.isAnomaly());
        assertEquals(13.0, result.getMedian());
        assertEquals(1.0, result.getMad());
        assertTrue(result.getScore() > 3.5);
        assertFalse(result.isFallbackUsed());
    }

    @Test
    void evaluateDoesNotTreatTrafficDropAsBolaAnomaly() {
        RobustZScoreResult result = calculator.evaluate(List.of(90.0, 91.0, 89.0, 90.0, 92.0), 10.0, 3.5, 10.0);

        assertFalse(result.isAnomaly());
        assertTrue(result.getScore() < 0.0);
    }

    @Test
    void evaluateHandlesZeroMadWithFallback() {
        RobustZScoreResult normal = calculator.evaluate(List.of(10.0, 10.0, 10.0, 10.0, 10.0), 12.0, 3.5, 10.0);
        RobustZScoreResult anomaly = calculator.evaluate(List.of(10.0, 10.0, 10.0, 10.0, 10.0), 25.0, 3.5, 10.0);

        assertFalse(normal.isAnomaly());
        assertTrue(normal.isFallbackUsed());
        assertTrue(anomaly.isAnomaly());
        assertTrue(anomaly.isFallbackUsed());
        assertEquals(4.5, anomaly.getScore());
    }
}
