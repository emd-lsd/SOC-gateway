package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.TppStatusResponse;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.enums.TppStatus;
import com.obsecuritygateway.decision.service.AuditService;
import com.obsecuritygateway.decision.service.RedisBlockService;
import com.obsecuritygateway.decision.service.TppRegistryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/tpp")
public class TppController {

    private final TppRegistryService tppRegistryService;
    private final RedisBlockService redisBlockService;
    private final AuditService auditService;

    public TppController(TppRegistryService tppRegistryService, RedisBlockService redisBlockService, AuditService auditService) {
        this.tppRegistryService = tppRegistryService;
        this.redisBlockService = redisBlockService;
        this.auditService = auditService;
    }

    @GetMapping("/{tppId}/status")
    public ResponseEntity<TppStatusResponse> status(@PathVariable String tppId) {
        return tppRegistryService.findByClientId(tppId)
                .map(tpp -> ResponseEntity.ok(new TppStatusResponse(tpp.getClientId(), tpp.getStatus().name())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{tppId}/unblock")
    public ResponseEntity<TppStatusResponse> unblock(@PathVariable String tppId) {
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
