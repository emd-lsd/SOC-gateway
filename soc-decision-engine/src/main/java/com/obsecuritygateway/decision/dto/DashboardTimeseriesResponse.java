package com.obsecuritygateway.decision.dto;

import java.util.List;

public record DashboardTimeseriesResponse(
        String metric,
        String period,
        String bucket,
        List<Point> points
) {
    public record Point(
            String bucketStart,
            String bucketEnd,
            long value
    ) {
    }
}
