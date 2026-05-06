package com.obsecuritygateway.decision.repository;

import com.obsecuritygateway.decision.entity.AutomatedResponseEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AutomatedResponseRepository extends JpaRepository<AutomatedResponseEntity, UUID> {

    Optional<AutomatedResponseEntity> findByIncidentId(UUID incidentId);

    Optional<AutomatedResponseEntity> findTopByIncident_Tpp_IdOrderByCreatedAtDesc(UUID tppId);
}
