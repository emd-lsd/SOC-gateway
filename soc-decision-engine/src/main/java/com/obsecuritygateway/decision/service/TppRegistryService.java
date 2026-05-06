package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import com.obsecuritygateway.decision.enums.TppStatus;
import com.obsecuritygateway.decision.repository.TppRegistryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class TppRegistryService {

    private final TppRegistryRepository repository;

    public TppRegistryService(TppRegistryRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public TppRegistryEntity findOrCreate(String clientId) {
        Optional<TppRegistryEntity> existing = repository.findByClientId(clientId);
        if (existing.isPresent()) {
            return existing.get();
        }
        Instant now = Instant.now();
        TppRegistryEntity entity = new TppRegistryEntity();
        entity.setId(UUID.randomUUID());
        entity.setClientId(clientId);
        entity.setStatus(TppStatus.ACTIVE);
        entity.setRegisteredAt(now);
        entity.setUpdatedAt(now);
        return repository.save(entity);
    }

    @Transactional
    public TppRegistryEntity updateStatus(TppRegistryEntity tpp, TppStatus status) {
        tpp.setStatus(status);
        tpp.setUpdatedAt(Instant.now());
        return repository.save(tpp);
    }

    @Transactional(readOnly = true)
    public Optional<TppRegistryEntity> findByClientId(String clientId) {
        return repository.findByClientId(clientId);
    }

    @Transactional(readOnly = true)
    public Page<TppRegistryEntity> list(Pageable pageable) {
        return repository.findAll(pageable);
    }
}
