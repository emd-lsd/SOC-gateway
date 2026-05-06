package com.obsecuritygateway.decision.repository;

import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.enums.RiskLevel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AiVerdictRepository extends JpaRepository<AiVerdictEntity, UUID> {

    Optional<AiVerdictEntity> findByIncidentId(UUID incidentId);

    long countByRiskLevel(RiskLevel riskLevel);
}
