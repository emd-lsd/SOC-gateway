package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.AutomatedResponseEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RecommendedAction;
import com.obsecuritygateway.decision.enums.ResponseAction;
import com.obsecuritygateway.decision.enums.ResponseSource;
import com.obsecuritygateway.decision.enums.ResponseStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.enums.TppStatus;
import com.obsecuritygateway.decision.repository.AutomatedResponseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AutomatedResponseService {

    private static final Logger log = LoggerFactory.getLogger(AutomatedResponseService.class);

    private final AutomatedResponseRepository repository;
    private final SocDecisionProperties properties;
    private final RedisBlockService redisBlockService;
    private final IncidentService incidentService;
    private final TppRegistryService tppRegistryService;
    private final AuditService auditService;

    public AutomatedResponseService(AutomatedResponseRepository repository,
                                    SocDecisionProperties properties,
                                    RedisBlockService redisBlockService,
                                    IncidentService incidentService,
                                    TppRegistryService tppRegistryService,
                                    AuditService auditService) {
        this.repository = repository;
        this.properties = properties;
        this.redisBlockService = redisBlockService;
        this.incidentService = incidentService;
        this.tppRegistryService = tppRegistryService;
        this.auditService = auditService;
    }

    @Transactional
    public Optional<AutomatedResponseEntity> createForVerdict(IncidentEntity incident, AiVerdictEntity verdict) {
        Optional<AutomatedResponseEntity> existing = repository.findByIncidentId(incident.getId());
        if (existing.isPresent()) {
            log.debug(
                    "Automated response already exists: incident_id={}, tpp_id={}, response_id={}, status={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    existing.get().getId(),
                    existing.get().getStatus()
            );
            return existing;
        }
        if (!shouldBlock(verdict)) {
            incidentService.updateStatus(incident, IncidentStatus.VERDICT_READY);
            log.info(
                    "No automatic block executed: incident_id={}, tpp_id={}, risk_level={}, confidence={}, recommended_action={}, min_confidence={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    verdict.getRiskLevel(),
                    verdict.getConfidenceScore(),
                    verdict.getRecommendedAction(),
                    properties.getDecision().getBlockMinConfidence()
            );
            return Optional.empty();
        }

        Instant now = Instant.now();
        Duration ttl = Duration.ofSeconds(verdict.getBlockTtlSeconds() == null || verdict.getBlockTtlSeconds() <= 0
                ? properties.getDecision().getBlockTtl().toSeconds()
                : verdict.getBlockTtlSeconds());
        AutomatedResponseEntity response = new AutomatedResponseEntity();
        response.setId(UUID.randomUUID());
        response.setIncident(incident);
        response.setActionTaken(ResponseAction.IMMEDIATE_BLOCK);
        response.setBlockTtlSec((int) ttl.toSeconds());
        response.setSource(sourceForMode());
        response.setReason(verdict.getReasoningSummary());
        response.setCreatedAt(now);

        if (properties.getDecision().isRequireHumanApprovalForBlock()) {
            response.setStatus(ResponseStatus.PROPOSED);
            incidentService.updateStatus(incident, IncidentStatus.RESPONSE_PROPOSED);
            log.info(
                    "Automatic block proposed for human approval: incident_id={}, tpp_id={}, response_id={}, ttl_seconds={}, reason={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    response.getId(),
                    ttl.toSeconds(),
                    response.getReason()
            );
            auditService.logSystemAction(incident, incident.getTpp(), AuditAction.AUTO_BLOCK_PROPOSED, "Automatic block proposed", Map.of("response_id", response.getId().toString()));
        } else {
            String redisKey = redisBlockService.block(incident.getTpp().getClientId(), incident.getIncidentId(), response.getId().toString(), response.getReason(), ttl);
            response.setRedisKey(redisKey);
            response.setStatus(ResponseStatus.EXECUTED);
            response.setExecutedAt(now);
            response.setExpiresAt(now.plus(ttl));
            tppRegistryService.updateStatus(incident.getTpp(), TppStatus.BLOCKED);
            incidentService.updateStatus(incident, IncidentStatus.BLOCKED);
            log.info(
                    "Automatic block executed: incident_id={}, tpp_id={}, redis_key={}, ttl_seconds={}, expires_at={}, reason={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    redisKey,
                    ttl.toSeconds(),
                    response.getExpiresAt(),
                    response.getReason()
            );
            auditService.logSystemAction(incident, incident.getTpp(), AuditAction.AUTO_BLOCK_CREATED, "Automatic block executed", Map.of(
                    "response_id", response.getId().toString(),
                    "redis_key", redisKey,
                    "ttl_seconds", ttl.toSeconds()
            ));
        }

        return Optional.of(repository.save(response));
    }

    @Transactional
    public AutomatedResponseEntity confirmBlock(IncidentEntity incident, String actor, String comment) {
        Instant now = Instant.now();
        AutomatedResponseEntity response = repository.findByIncidentId(incident.getId()).orElseGet(() -> {
            AutomatedResponseEntity manualResponse = new AutomatedResponseEntity();
            manualResponse.setId(UUID.randomUUID());
            manualResponse.setIncident(incident);
            manualResponse.setActionTaken(ResponseAction.IMMEDIATE_BLOCK);
            manualResponse.setSource(ResponseSource.SOC_OPERATOR);
            manualResponse.setStatus(ResponseStatus.PROPOSED);
            manualResponse.setReason(comment == null || comment.isBlank() ? "Manual block confirmed by SOC operator" : comment);
            manualResponse.setBlockTtlSec((int) properties.getDecision().getBlockTtl().toSeconds());
            manualResponse.setCreatedAt(now);
            return manualResponse;
        });

        if (response.getStatus() == ResponseStatus.EXECUTED) {
            return response;
        }

        Duration ttl = Duration.ofSeconds(response.getBlockTtlSec() == null || response.getBlockTtlSec() <= 0
                ? properties.getDecision().getBlockTtl().toSeconds()
                : response.getBlockTtlSec());
        String reason = comment == null || comment.isBlank() ? response.getReason() : comment;
        String redisKey = redisBlockService.block(incident.getTpp().getClientId(), incident.getIncidentId(), response.getId().toString(), reason, ttl);

        response.setRedisKey(redisKey);
        response.setStatus(ResponseStatus.EXECUTED);
        response.setExecutedAt(now);
        response.setExpiresAt(now.plus(ttl));
        if (response.getReason() == null || response.getReason().isBlank()) {
            response.setReason(reason);
        }
        tppRegistryService.updateStatus(incident.getTpp(), TppStatus.BLOCKED);
        incidentService.updateStatus(incident, IncidentStatus.BLOCKED);

        log.info(
                "Manual block confirmed: incident_id={}, tpp_id={}, actor={}, redis_key={}, ttl_seconds={}, expires_at={}",
                incident.getIncidentId(),
                incident.getTpp().getClientId(),
                actor,
                redisKey,
                ttl.toSeconds(),
                response.getExpiresAt()
        );
        auditService.logSystemAction(incident, incident.getTpp(), AuditAction.MANUAL_BLOCK_CONFIRMED, reason, Map.of(
                "actor", actor == null || actor.isBlank() ? "SOC_OPERATOR" : actor,
                "response_id", response.getId().toString(),
                "redis_key", redisKey,
                "ttl_seconds", ttl.toSeconds()
        ));
        return repository.save(response);
    }

    private boolean shouldBlock(AiVerdictEntity verdict) {
        return verdict.getRecommendedAction() == RecommendedAction.IMMEDIATE_BLOCK
                && verdict.getRiskLevel().ordinal() >= RiskLevel.CRITICAL.ordinal()
                && verdict.getConfidenceScore().compareTo(BigDecimal.valueOf(properties.getDecision().getBlockMinConfidence())) >= 0;
    }

    private ResponseSource sourceForMode() {
        String mode = properties.getDecision().getMode();
        if ("mock-llm".equalsIgnoreCase(mode)) {
            return ResponseSource.MOCK_LLM;
        }
        if ("rule-based".equalsIgnoreCase(mode)) {
            return ResponseSource.RULE_BASED;
        }
        return ResponseSource.AI;
    }
}
