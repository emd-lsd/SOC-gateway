package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.IncidentFilterRequest;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.enums.RiskLevel;
import com.obsecuritygateway.decision.repository.AiVerdictRepository;
import com.obsecuritygateway.decision.repository.AutomatedResponseRepository;
import com.obsecuritygateway.decision.service.AuditService;
import com.obsecuritygateway.decision.service.AutomatedResponseService;
import com.obsecuritygateway.decision.service.IncidentService;
import com.obsecuritygateway.decision.service.RedisBlockService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentControllerTest {

    @Mock
    private IncidentService incidentService;
    @Mock
    private AuditService auditService;
    @Mock
    private AiVerdictRepository aiVerdictRepository;
    @Mock
    private AutomatedResponseRepository automatedResponseRepository;
    @Mock
    private AutomatedResponseService automatedResponseService;
    @Mock
    private RedisBlockService redisBlockService;

    @Test
    void listPassesFiltersAndRiskSortToService() {
        IncidentController controller = new IncidentController(
                incidentService,
                auditService,
                aiVerdictRepository,
                automatedResponseRepository,
                automatedResponseService,
                redisBlockService
        );
        when(incidentService.list(any(IncidentFilterRequest.class), any(Pageable.class)))
                .thenReturn(new PageImpl<IncidentEntity>(List.of()));

        Instant from = Instant.parse("2026-05-06T10:00:00Z");
        Instant to = Instant.parse("2026-05-06T11:00:00Z");

        Page<?> response = controller.list(
                0,
                25,
                IncidentStatus.BLOCKED,
                RiskLevel.CRITICAL,
                "client_A",
                from,
                to,
                "incident-42",
                "riskLevel",
                "asc"
        );

        ArgumentCaptor<IncidentFilterRequest> filterCaptor = ArgumentCaptor.forClass(IncidentFilterRequest.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        org.mockito.Mockito.verify(incidentService).list(filterCaptor.capture(), pageableCaptor.capture());

        IncidentFilterRequest filter = filterCaptor.getValue();
        assertThat(filter.status()).isEqualTo(IncidentStatus.BLOCKED);
        assertThat(filter.riskLevel()).isEqualTo(RiskLevel.CRITICAL);
        assertThat(filter.tppId()).isEqualTo("client_A");
        assertThat(filter.from()).isEqualTo(from);
        assertThat(filter.to()).isEqualTo(to);
        assertThat(filter.search()).isEqualTo("incident-42");

        Pageable pageable = pageableCaptor.getValue();
        Sort.Order riskOrder = pageable.getSort().getOrderFor("aiVerdict.riskLevel");
        assertThat(riskOrder).isNotNull();
        assertThat(riskOrder.getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(response.getTotalElements()).isZero();
    }
}
