package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.entity.TppRegistryEntity;
import com.obsecuritygateway.decision.dto.DashboardTimeseriesResponse;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.repository.AiVerdictRepository;
import com.obsecuritygateway.decision.repository.IncidentRepository;
import com.obsecuritygateway.decision.repository.TppRegistryRepository;
import com.obsecuritygateway.decision.service.RedisBlockService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock
    private IncidentRepository incidentRepository;
    @Mock
    private AiVerdictRepository aiVerdictRepository;
    @Mock
    private TppRegistryRepository tppRegistryRepository;
    @Mock
    private RedisBlockService redisBlockService;

    @Test
    void timeseriesAggregatesCriticalIncidentsByBuckets() {
        DashboardController controller = new DashboardController(
                incidentRepository,
                aiVerdictRepository,
                tppRegistryRepository,
                redisBlockService
        );
        IncidentEntity criticalIncident = incident("client_A", IncidentStatus.BLOCKED, RiskLevel.CRITICAL, Instant.now().minusSeconds(600));
        IncidentEntity lowIncident = incident("client_B", IncidentStatus.RECEIVED, RiskLevel.LOW, Instant.now().minusSeconds(300));
        when(incidentRepository.findAll(org.mockito.ArgumentMatchers.<Specification<IncidentEntity>>any()))
                .thenReturn(List.of(criticalIncident, lowIncident));

        var response = controller.timeseries("critical_incidents_count", "1h", "PT15M");

        assertThat(response.metric()).isEqualTo("critical_incidents_count");
        assertThat(response.period()).isEqualTo("1h");
        assertThat(response.bucket()).isEqualTo("PT15M");
        assertThat(response.points()).hasSize(4);
        assertThat(response.points().stream().mapToLong(DashboardTimeseriesResponse.Point::value).sum()).isEqualTo(1);
    }

    private static IncidentEntity incident(String clientId, IncidentStatus status, RiskLevel riskLevel, Instant createdAt) {
        TppRegistryEntity tpp = new TppRegistryEntity();
        tpp.setId(UUID.randomUUID());
        tpp.setClientId(clientId);

        IncidentEntity incident = new IncidentEntity();
        incident.setId(UUID.randomUUID());
        incident.setIncidentId(UUID.randomUUID().toString());
        incident.setTpp(tpp);
        incident.setStatus(status);
        incident.setCreatedAt(createdAt);
        incident.setEventTimestamp(createdAt);

        AiVerdictEntity verdict = new AiVerdictEntity();
        verdict.setRiskLevel(riskLevel);
        incident.setAiVerdict(verdict);
        return incident;
    }

}
