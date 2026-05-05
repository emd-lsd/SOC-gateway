package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.dto.DecisionEvaluationResult;
import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.repository.AiVerdictRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AiVerdictService {

    private final AiVerdictRepository repository;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    public AiVerdictService(AiVerdictRepository repository, ObjectMapper objectMapper, AuditService auditService) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
    }

    @Transactional
    public AiVerdictEntity saveIfAbsent(IncidentEntity incident, DecisionEvaluationResult result) {
        Optional<AiVerdictEntity> existing = repository.findByIncidentId(incident.getId());
        if (existing.isPresent()) {
            return existing.get();
        }

        AiVerdictEntity entity = new AiVerdictEntity();
        entity.setId(UUID.randomUUID());
        entity.setIncident(incident);
        entity.setProvider(result.getProvider());
        entity.setModel(result.getModel());
        entity.setRiskLevel(result.getVerdict().getRiskLevel());
        entity.setConfidenceScore(BigDecimal.valueOf(result.getVerdict().getConfidenceScore()));
        entity.setAttackType(result.getVerdict().getAttackType());
        entity.setRecommendedAction(result.getVerdict().getRecommendedAction());
        entity.setBlockTtlSeconds(result.getVerdict().getBlockTtlSeconds());
        entity.setReasoningText(result.getVerdict().getReasoningText());
        entity.setReasoningSummary(result.getVerdict().getReasoningSummary());
        entity.setOperatorNote(result.getVerdict().getOperatorNote());
        entity.setRawPrompt(result.getRawPrompt());
        JsonNode structuredOutput = objectMapper.valueToTree(result.getVerdict());
        entity.setStructuredOutput(structuredOutput);
        entity.setRawResponse(result.getRawResponse() == null ? structuredOutput : result.getRawResponse());
        entity.setProcessedBySoc(false);
        entity.setCreatedAt(Instant.now());
        AiVerdictEntity saved = repository.save(entity);
        auditService.logSystemAction(incident, incident.getTpp(), AuditAction.VERDICT_CREATED, "AI verdict created", Map.of(
                "provider", result.getProvider(),
                "model", result.getModel(),
                "risk_level", result.getVerdict().getRiskLevel().name()
        ));
        return saved;
    }
}
