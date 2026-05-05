package com.obsecuritygateway.decision.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.obsecuritygateway.decision.dto.SecurityIncidentEvent;
import com.obsecuritygateway.decision.service.IncidentProcessorFacade;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class IncidentKafkaConsumerTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final IncidentProcessorFacade processorFacade = mock(IncidentProcessorFacade.class);
    private final IncidentKafkaConsumer consumer = new IncidentKafkaConsumer(objectMapper, processorFacade);

    @Test
    void stripsBomAndWhitespaceBeforeParsingPayload() {
        String payload = "\uFEFF  {"
                + "\"incident_id\":\"incident-1\","
                + "\"tpp_id\":\"client_A\","
                + "\"timestamp\":\"2026-05-05T20:32:04Z\","
                + "\"window_start\":\"2026-05-05T20:31:44Z\","
                + "\"window_end\":\"2026-05-05T20:32:04Z\","
                + "\"tripped_metric\":\"Unique_Account_IDs_Count\","
                + "\"baseline_median\":3.0,"
                + "\"baseline_mad\":0.0,"
                + "\"current_window_value\":30.0,"
                + "\"calculated_robust_z_score\":4.5,"
                + "\"threshold\":3.5,"
                + "\"algorithm\":\"ROBUST_Z_SCORE_MEDIAN_MAD\","
                + "\"history_windows_count\":3,"
                + "\"recent_endpoints_accessed\":[\"/api/v1/accounts/101\"]"
                + "}  ";

        consumer.consume(payload);

        ArgumentCaptor<SecurityIncidentEvent> eventCaptor = ArgumentCaptor.forClass(SecurityIncidentEvent.class);
        verify(processorFacade).process(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getTppId()).isEqualTo("client_A");
        assertThat(eventCaptor.getValue().getIncidentId()).isEqualTo("incident-1");
    }
}
