package com.obsecuritygateway.decision.repository;

import com.obsecuritygateway.decision.entity.SocAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SocAuditLogRepository extends JpaRepository<SocAuditLogEntity, UUID> {
}
