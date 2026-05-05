package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.IncidentResponse;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.service.AuditService;
import com.obsecuritygateway.decision.service.IncidentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;
    private final AuditService auditService;

    public IncidentController(IncidentService incidentService, AuditService auditService) {
        this.incidentService = incidentService;
        this.auditService = auditService;
    }

    @GetMapping
    public Page<IncidentResponse> list(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return incidentService.list(PageRequest.of(page, Math.min(size, 100))).map(IncidentResponse::from);
    }

    @GetMapping("/{incidentId}")
    public ResponseEntity<IncidentResponse> get(@PathVariable String incidentId) {
        return incidentService.findByIncidentId(incidentId)
                .map(IncidentResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{incidentId}/false-positive")
    public ResponseEntity<IncidentResponse> markFalsePositive(@PathVariable String incidentId,
                                                              @RequestParam(defaultValue = "Marked as false positive") String comment) {
        return incidentService.findByIncidentId(incidentId)
                .map(incident -> {
                    incidentService.updateStatus(incident, IncidentStatus.FALSE_POSITIVE);
                    auditService.logSystemAction(incident, incident.getTpp(), AuditAction.FALSE_POSITIVE_MARKED, comment, Map.of("actor", "SOC_OPERATOR"));
                    return ResponseEntity.ok(IncidentResponse.from(incident));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
