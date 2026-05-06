package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.TppClientResponse;
import com.obsecuritygateway.decision.dto.TppStatusResponse;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.enums.TppStatus;
import com.obsecuritygateway.decision.repository.AutomatedResponseRepository;
import com.obsecuritygateway.decision.repository.IncidentRepository;
import com.obsecuritygateway.decision.service.AuditService;
import com.obsecuritygateway.decision.service.RedisBlockService;
import com.obsecuritygateway.decision.service.TppRegistryService;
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

import java.util.Map;

@RestController
@RequestMapping("/api/tpp")
public class TppController {

    private static final Logger log = LoggerFactory.getLogger(TppController.class);

    private final TppRegistryService tppRegistryService;
    private final RedisBlockService redisBlockService;
    private final AuditService auditService;
    private final IncidentRepository incidentRepository;
    private final AutomatedResponseRepository automatedResponseRepository;

    public TppController(TppRegistryService tppRegistryService,
                         RedisBlockService redisBlockService,
                         AuditService auditService,
                         IncidentRepository incidentRepository,
                         AutomatedResponseRepository automatedResponseRepository) {
        this.tppRegistryService = tppRegistryService;
        this.redisBlockService = redisBlockService;
        this.auditService = auditService;
        this.incidentRepository = incidentRepository;
        this.automatedResponseRepository = automatedResponseRepository;
    }

    @GetMapping
    public Page<TppClientResponse> list(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        Page<TppClientResponse> response = tppRegistryService.list(PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "updatedAt")))
                .map(tpp -> {
                    boolean currentlyBlocked = redisBlockService.isBlocked(tpp.getClientId());
                    return TppClientResponse.from(
                            tpp,
                            incidentRepository.countByTppId(tpp.getId()),
                            incidentRepository.findTopByTppIdOrderByCreatedAtDesc(tpp.getId()).orElse(null),
                            automatedResponseRepository.findTopByIncident_Tpp_IdOrderByCreatedAtDesc(tpp.getId()).orElse(null),
                            currentlyBlocked,
                            redisBlockService.ttl(tpp.getClientId()).map(duration -> duration.toSeconds()).orElse(null)
                    );
                });
        log.info("TPP client list loaded: page={}, size={}, returned={}, total={}", page, Math.min(size, 100), response.getNumberOfElements(), response.getTotalElements());
        return response;
    }

    @GetMapping("/{tppId}/status")
    public ResponseEntity<TppStatusResponse> status(@PathVariable String tppId) {
        log.info("TPP status requested: tpp_id={}", tppId);
        return tppRegistryService.findByClientId(tppId)
                .map(tpp -> ResponseEntity.ok(new TppStatusResponse(tpp.getClientId(), redisBlockService.isBlocked(tpp.getClientId()) ? TppStatus.BLOCKED.name() : TppStatus.ACTIVE.name())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{tppId}/unblock")
    public ResponseEntity<TppStatusResponse> unblock(@PathVariable String tppId) {
        log.info("TPP unblock requested: tpp_id={}", tppId);
        return tppRegistryService.findByClientId(tppId)
                .map(tpp -> {
                    redisBlockService.unblock(tpp.getClientId());
                    tppRegistryService.updateStatus(tpp, TppStatus.ACTIVE);
                    auditService.logSystemAction(null, tpp, AuditAction.TPP_UNBLOCKED, "TPP unblocked manually", Map.of("actor", "SOC_OPERATOR"));
                    return ResponseEntity.ok(new TppStatusResponse(tpp.getClientId(), TppStatus.ACTIVE.name()));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
