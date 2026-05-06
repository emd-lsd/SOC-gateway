package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.dto.SecurityIncidentEvent;
import com.obsecuritygateway.decision.dto.IncidentFilterRequest;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.repository.IncidentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class IncidentService {

    private final IncidentRepository repository;
    private final TppRegistryService tppRegistryService;
    private final ObjectMapper objectMapper;

    public IncidentService(IncidentRepository repository, TppRegistryService tppRegistryService, ObjectMapper objectMapper) {
        this.repository = repository;
        this.tppRegistryService = tppRegistryService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public IncidentEntity saveIfNew(SecurityIncidentEvent event) {
        Optional<IncidentEntity> existing = repository.findByIncidentId(event.getIncidentId());
        if (existing.isPresent()) {
            return existing.get();
        }

        TppRegistryEntity tpp = tppRegistryService.findOrCreate(event.getTppId());
        Instant now = Instant.now();
        IncidentEntity entity = new IncidentEntity();
        entity.setId(UUID.randomUUID());
        entity.setIncidentId(event.getIncidentId());
        entity.setTpp(tpp);
        entity.setEventTimestamp(parseInstant(event.getTimestamp(), now));
        entity.setWindowStart(parseInstant(event.getWindowStart(), null));
        entity.setWindowEnd(parseInstant(event.getWindowEnd(), null));
        entity.setTrippedMetric(event.getTrippedMetric());
        entity.setBaselineMedian(decimal(event.getBaselineMedian()));
        entity.setBaselineMad(decimal(event.getBaselineMad()));
        entity.setCurrentWindowValue(decimal(event.getCurrentWindowValue()));
        entity.setCalculatedRobustZScore(decimal(event.getCalculatedRobustZScore()));
        entity.setThreshold(decimal(event.getThreshold()));
        entity.setAlgorithm(event.getAlgorithm());
        entity.setHistoryWindowsCount(event.getHistoryWindowsCount());
        entity.setRecentEndpointsAccessed(objectMapper.valueToTree(event.getRecentEndpointsAccessed()));
        entity.setRawIncident(objectMapper.valueToTree(event));
        entity.setStatus(IncidentStatus.RECEIVED);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }

    @Transactional
    public IncidentEntity updateStatus(IncidentEntity incident, IncidentStatus status) {
        incident.setStatus(status);
        incident.setUpdatedAt(Instant.now());
        return repository.save(incident);
    }

    @Transactional(readOnly = true)
    public Page<IncidentEntity> list(Pageable pageable) {
        return repository.findAll(pageable);
    }

    public Page<IncidentEntity> list(IncidentFilterRequest filter, Pageable pageable) {
        return repository.findAll(IncidentSpecifications.byFilter(filter), pageable);
    }

    @Transactional(readOnly = true)
    public Optional<IncidentEntity> findByIncidentId(String incidentId) {
        return repository.findByIncidentId(incidentId);
    }

    private Instant parseInstant(String value, Instant fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return Instant.parse(value);
    }

    private BigDecimal decimal(Double value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }
}
