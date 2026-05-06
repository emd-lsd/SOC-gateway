package com.obsecuritygateway.decision.repository;

import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<IncidentEntity, UUID>, JpaSpecificationExecutor<IncidentEntity> {

    Optional<IncidentEntity> findByIncidentId(String incidentId);

    Page<IncidentEntity> findByStatus(IncidentStatus status, Pageable pageable);

    long countByStatus(IncidentStatus status);

    long countByTppId(UUID tppId);

    Optional<IncidentEntity> findTopByTppIdOrderByCreatedAtDesc(UUID tppId);

    Optional<IncidentEntity> findTopByOrderByCreatedAtDesc();
}
