package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.DashboardSummaryResponse;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.enums.TppStatus;
import com.obsecuritygateway.decision.repository.AiVerdictRepository;
import com.obsecuritygateway.decision.repository.IncidentRepository;
import com.obsecuritygateway.decision.repository.TppRegistryRepository;
import com.obsecuritygateway.decision.service.RedisBlockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
