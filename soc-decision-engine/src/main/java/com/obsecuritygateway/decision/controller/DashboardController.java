package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.DashboardSummaryResponse;
import com.obsecuritygateway.decision.dto.DashboardTimeseriesResponse;
import com.obsecuritygateway.decision.dto.IncidentFilterRequest;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.enums.TppStatus;
import com.obsecuritygateway.decision.repository.AiVerdictRepository;
import com.obsecuritygateway.decision.repository.IncidentRepository;
import com.obsecuritygateway.decision.repository.TppRegistryRepository;
import com.obsecuritygateway.decision.service.RedisBlockService;
import com.obsecuritygateway.decision.service.IncidentSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);

    private final IncidentRepository incidentRepository;
    private final AiVerdictRepository aiVerdictRepository;
    private final TppRegistryRepository tppRegistryRepository;
    private final RedisBlockService redisBlockService;

    public DashboardController(IncidentRepository incidentRepository,
                               AiVerdictRepository aiVerdictRepository,
                               TppRegistryRepository tppRegistryRepository,
                               RedisBlockService redisBlockService) {
        this.incidentRepository = incidentRepository;
        this.aiVerdictRepository = aiVerdictRepository;
        this.tppRegistryRepository = tppRegistryRepository;
        this.redisBlockService = redisBlockService;
    }

    @GetMapping("/summary")
    public DashboardSummaryResponse summary() {
        long activeIncidents = incidentRepository.countByStatus(IncidentStatus.RECEIVED)
                + incidentRepository.countByStatus(IncidentStatus.VERDICT_READY)
                + incidentRepository.countByStatus(IncidentStatus.RESPONSE_PROPOSED)
                + incidentRepository.countByStatus(IncidentStatus.BLOCKED);
        String lastIncidentAt = incidentRepository.findTopByOrderByCreatedAtDesc()
                .map(incident -> incident.getCreatedAt().toString())
                .orElse(null);
        DashboardSummaryResponse response = new DashboardSummaryResponse(
                incidentRepository.count(),
                activeIncidents,
                aiVerdictRepository.countByRiskLevel(RiskLevel.CRITICAL),
                tppRegistryRepository.findAll().stream().filter(tpp -> redisBlockService.isBlocked(tpp.getClientId())).count(),
                lastIncidentAt,
                "OPERATIONAL"
        );
        log.info("Dashboard summary loaded: total_incidents={}, active_incidents={}, critical_incidents={}, blocked_tpp={}",
                response.totalIncidents(), response.activeIncidents(), response.criticalIncidents(), response.blockedTpp());
        return response;
    }

    @GetMapping("/timeseries")
    public DashboardTimeseriesResponse timeseries(@RequestParam(defaultValue = "incidents_count") String metric,
                                                  @RequestParam(defaultValue = "24h") String period,
                                                  @RequestParam(required = false) String bucket) {
        TimeRange range = resolveRange(period, bucket);
        IncidentFilterRequest filter = new IncidentFilterRequest(null, null, null, range.from(), range.to(), null);
        List<IncidentEntity> incidents = incidentRepository.findAll(IncidentSpecifications.byFilter(filter));
        List<DashboardTimeseriesResponse.Point> points = buildPoints(incidents, metric, range);
        DashboardTimeseriesResponse response = new DashboardTimeseriesResponse(metric, period, range.bucket().toString(), points);
        long total = points.stream().mapToLong(DashboardTimeseriesResponse.Point::value).sum();
        log.info("Dashboard timeseries loaded: metric={}, period={}, bucket={}, points={}, total_value={}",
                metric, period, range.bucket(), points.size(), total);
        return response;
    }

    private List<DashboardTimeseriesResponse.Point> buildPoints(List<IncidentEntity> incidents, String metric, TimeRange range) {
        List<DashboardTimeseriesResponse.Point> points = new ArrayList<>();
        Instant bucketStart = range.from();
        while (bucketStart.isBefore(range.to())) {
            Instant bucketEnd = bucketStart.plus(range.bucket());
            Instant currentStart = bucketStart;
            Instant currentEnd = bucketEnd.isAfter(range.to()) ? range.to() : bucketEnd;
            long value = countMetric(incidents, metric, currentStart, currentEnd);
            points.add(new DashboardTimeseriesResponse.Point(currentStart.toString(), currentEnd.toString(), value));
            bucketStart = bucketEnd;
        }
        return points;
    }

    private long countMetric(List<IncidentEntity> incidents, String metric, Instant bucketStart, Instant bucketEnd) {
        return switch (metric) {
            case "critical_incidents_count" -> incidents.stream()
                    .filter(incident -> inBucket(incident, bucketStart, bucketEnd))
                    .filter(incident -> incident.getAiVerdict() != null && incident.getAiVerdict().getRiskLevel() == RiskLevel.CRITICAL)
                    .count();
            case "blocked_tpp_count" -> incidents.stream()
                    .filter(incident -> inBucket(incident, bucketStart, bucketEnd))
                    .filter(incident -> incident.getStatus() == IncidentStatus.BLOCKED)
                    .map(incident -> incident.getTpp().getClientId())
                    .distinct()
                    .count();
            default -> incidents.stream()
                    .filter(incident -> inBucket(incident, bucketStart, bucketEnd))
                    .count();
        };
    }

    private boolean inBucket(IncidentEntity incident, Instant bucketStart, Instant bucketEnd) {
        Instant timestamp = incident.getCreatedAt();
        return !timestamp.isBefore(bucketStart) && timestamp.isBefore(bucketEnd);
    }

    private TimeRange resolveRange(String period, String bucket) {
        Instant to = Instant.now();
        Duration periodDuration = switch (period) {
            case "1h" -> Duration.ofHours(1);
            case "7d" -> Duration.ofDays(7);
            case "30d" -> Duration.ofDays(30);
            default -> Duration.ofHours(24);
        };
        Duration bucketDuration = bucket == null || bucket.isBlank()
                ? defaultBucket(period)
                : Duration.parse(bucket);
        return new TimeRange(to.minus(periodDuration), to, bucketDuration);
    }

    private Duration defaultBucket(String period) {
        return switch (period) {
            case "1h" -> Duration.ofMinutes(5);
            case "7d" -> Duration.ofHours(6);
            case "30d" -> Duration.ofDays(1);
            default -> Duration.ofHours(1);
        };
    }

    private record TimeRange(Instant from, Instant to, Duration bucket) {
    }
}
