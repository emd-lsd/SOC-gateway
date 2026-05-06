package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.IncidentDetailsResponse;
import com.obsecuritygateway.decision.dto.IncidentFilterRequest;
import com.obsecuritygateway.decision.dto.IncidentResponse;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.repository.AiVerdictRepository;
import com.obsecuritygateway.decision.repository.AutomatedResponseRepository;
import com.obsecuritygateway.decision.service.AuditService;
import com.obsecuritygateway.decision.service.AutomatedResponseService;
import com.obsecuritygateway.decision.service.IncidentService;
import com.obsecuritygateway.decision.service.RedisBlockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private static final Logger log = LoggerFactory.getLogger(IncidentController.class);

    private final IncidentService incidentService;
    private final AuditService auditService;
    private final AiVerdictRepository aiVerdictRepository;
    private final AutomatedResponseRepository automatedResponseRepository;
    private final AutomatedResponseService automatedResponseService;
    private final RedisBlockService redisBlockService;

    public IncidentController(IncidentService incidentService,
                              AuditService auditService,
                              AiVerdictRepository aiVerdictRepository,
                              AutomatedResponseRepository automatedResponseRepository,
                              AutomatedResponseService automatedResponseService,
                              RedisBlockService redisBlockService) {
        this.incidentService = incidentService;
        this.auditService = auditService;
        this.aiVerdictRepository = aiVerdictRepository;
        this.automatedResponseRepository = automatedResponseRepository;
        this.automatedResponseService = automatedResponseService;
        this.redisBlockService = redisBlockService;
    }

    @GetMapping
    public Page<IncidentResponse> list(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @RequestParam(required = false) IncidentStatus status,
                                       @RequestParam(required = false) RiskLevel riskLevel,
                                       @RequestParam(required = false) String tppId,
                                       @RequestParam(required = false) Instant from,
                                       @RequestParam(required = false) Instant to,
                                       @RequestParam(required = false) String search,
                                       @RequestParam(defaultValue = "createdAt") String sort,
                                       @RequestParam(defaultValue = "desc") String direction) {
        int requestedSize = Math.min(size, 100);
        IncidentFilterRequest filter = new IncidentFilterRequest(status, riskLevel, tppId, from, to, search);
        Page<IncidentResponse> response = incidentService.list(
                        filter,
                        PageRequest.of(page, requestedSize, resolveSort(sort, direction))
                )
                .map(incident -> IncidentResponse.from(incident, aiVerdictRepository.findByIncidentId(incident.getId()).orElse(null)));
        log.info("Incident list loaded: page={}, size={}, status={}, risk_level={}, tpp_id={}, from={}, to={}, search_present={}, sort={}, direction={}, returned={}, total={}",
                page, requestedSize, status, riskLevel, tppId, from, to, search != null && !search.isBlank(), sort, direction,
                response.getNumberOfElements(), response.getTotalElements());
        return response;
    }

    @GetMapping("/{incidentId}")
    public ResponseEntity<IncidentDetailsResponse> get(@PathVariable String incidentId) {
        log.info("Incident details requested: incident_id={}", incidentId);
        return incidentService.findByIncidentId(incidentId)
                .map(incident -> IncidentDetailsResponse.from(
                        incident,
                        aiVerdictRepository.findByIncidentId(incident.getId()).orElse(null),
                        automatedResponseRepository.findByIncidentId(incident.getId()).orElse(null),
                        redisBlockService.isBlocked(incident.getTpp().getClientId()),
                        redisBlockService.ttl(incident.getTpp().getClientId()).map(duration -> duration.toSeconds()).orElse(null)
                ))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{incidentId}/false-positive")
    public ResponseEntity<IncidentResponse> markFalsePositive(@PathVariable String incidentId,
                                                              @RequestParam(defaultValue = "Marked as false positive") String comment) {
        log.info("Incident false-positive requested: incident_id={}", incidentId);
        return incidentService.findByIncidentId(incidentId)
                .map(incident -> {
                    incidentService.updateStatus(incident, IncidentStatus.FALSE_POSITIVE);
                    auditService.logSystemAction(incident, incident.getTpp(), AuditAction.FALSE_POSITIVE_MARKED, comment, Map.of("actor", "SOC_OPERATOR"));
                    return ResponseEntity.ok(IncidentResponse.from(incident));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{incidentId}/block")
    public ResponseEntity<IncidentDetailsResponse> confirmBlock(@PathVariable String incidentId,
                                                                @RequestParam(defaultValue = "SOC_OPERATOR") String actor,
                                                                @RequestParam(defaultValue = "Manual block confirmed") String comment) {
        log.info("Incident manual block confirmation requested: incident_id={}, actor={}", incidentId, actor);
        return incidentService.findByIncidentId(incidentId)
                .map(incident -> {
                    automatedResponseService.confirmBlock(incident, actor, comment);
                    IncidentDetailsResponse response = incidentService.findByIncidentId(incidentId)
                            .map(updated -> IncidentDetailsResponse.from(
                                    updated,
                                    aiVerdictRepository.findByIncidentId(updated.getId()).orElse(null),
                                    automatedResponseRepository.findByIncidentId(updated.getId()).orElse(null),
                                    redisBlockService.isBlocked(updated.getTpp().getClientId()),
                                    redisBlockService.ttl(updated.getTpp().getClientId()).map(duration -> duration.toSeconds()).orElse(null)
                            ))
                            .orElseGet(() -> IncidentDetailsResponse.from(incident, null, null));
                    return ResponseEntity.ok(response);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private Sort resolveSort(String sort, String direction) {
        Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return switch (sort) {
            case "eventTimestamp" -> Sort.by(sortDirection, "eventTimestamp");
            case "status" -> Sort.by(sortDirection, "status");
            case "tppId" -> Sort.by(sortDirection, "tpp.clientId");
            case "riskLevel" -> Sort.by(sortDirection, "aiVerdict.riskLevel");
            default -> Sort.by(sortDirection, "createdAt");
        };
    }
}
