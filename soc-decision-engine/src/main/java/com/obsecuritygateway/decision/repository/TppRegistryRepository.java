package com.obsecuritygateway.decision.repository;

import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TppRegistryRepository extends JpaRepository<TppRegistryEntity, UUID> {

    Optional<TppRegistryEntity> findByClientId(String clientId);

    long countByStatus(com.obsecuritygateway.decision.enums.TppStatus status);
}
