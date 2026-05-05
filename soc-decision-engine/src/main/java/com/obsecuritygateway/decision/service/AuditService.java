package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.entity.SocAuditLogEntity;
import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.repository.SocAuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final SocAuditLogRepository repository;
    private final ObjectMapper objectMapper;

    public AuditService(SocAuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void logSystemAction(IncidentEntity incident, TppRegistryEntity tpp, AuditAction action, String comment, Map<String, Object> details) {
        SocAuditLogEntity entity = new SocAuditLogEntity();
        entity.setId(UUID.randomUUID());
        entity.setIncident(incident);
        entity.setTpp(tpp);
        entity.setManualAction(action);
        entity.setResolutionComment(comment);
        JsonNode detailsNode = objectMapper.valueToTree(details == null ? Map.of("actor", "AI_DECISION_SERVICE") : details);
        entity.setDetails(detailsNode);
        entity.setLoggedAt(Instant.now());
        repository.save(entity);
    }
}
