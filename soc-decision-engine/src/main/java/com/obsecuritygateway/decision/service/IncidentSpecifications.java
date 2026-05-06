package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.IncidentFilterRequest;
import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class IncidentSpecifications {

    private IncidentSpecifications() {
    }

    public static Specification<IncidentEntity> byFilter(IncidentFilterRequest filter) {
        return (root, query, criteriaBuilder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();

            if (filter.status() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), filter.status()));
            }
            if (filter.from() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("eventTimestamp"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("eventTimestamp"), filter.to()));
            }
            if (hasText(filter.tppId())) {
                Join<IncidentEntity, TppRegistryEntity> tpp = root.join("tpp", JoinType.INNER);
                predicates.add(criteriaBuilder.equal(criteriaBuilder.lower(tpp.get("clientId")), filter.tppId().trim().toLowerCase()));
            }
            if (filter.riskLevel() != null) {
                Join<IncidentEntity, AiVerdictEntity> verdict = root.join("aiVerdict", JoinType.LEFT);
                predicates.add(criteriaBuilder.equal(verdict.get("riskLevel"), filter.riskLevel()));
            }
            if (hasText(filter.search())) {
                Join<IncidentEntity, TppRegistryEntity> tpp = root.join("tpp", JoinType.INNER);
                String like = "%" + filter.search().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("incidentId")), like),
                        criteriaBuilder.like(criteriaBuilder.lower(tpp.get("clientId")), like)
                ));
            }

            return criteriaBuilder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
