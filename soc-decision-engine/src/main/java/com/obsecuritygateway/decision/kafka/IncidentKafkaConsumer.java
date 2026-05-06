package com.obsecuritygateway.decision.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.dto.SecurityIncidentEvent;
import com.obsecuritygateway.decision.service.IncidentProcessorFacade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class IncidentKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(IncidentKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final IncidentProcessorFacade processorFacade;

    public IncidentKafkaConsumer(ObjectMapper objectMapper, IncidentProcessorFacade processorFacade) {
        this.objectMapper = objectMapper;
        this.processorFacade = processorFacade;
    }

    @KafkaListener(
            topics = "${soc.kafka.incidents-topic}",
            groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${soc.kafka.consumer-enabled:true}"
    )
    public void consume(String payload) {
        String normalizedPayload = normalizePayload(payload);
        try {
            SecurityIncidentEvent event = objectMapper.readValue(normalizedPayload, SecurityIncidentEvent.class);
            log.debug(
                    "Kafka security incident received: incident_id={}, tpp_id={}, metric={}, robust_z_score={}, current_value={}",
                    event.getIncidentId(),
                    event.getTppId(),
                    event.getTrippedMetric(),
                    event.getCalculatedRobustZScore(),
                    event.getCurrentWindowValue()
            );
            processorFacade.process(event);
        } catch (Exception ex) {
            log.error("Failed to process security incident payload: {}", normalizedPayload, ex);
            throw new IllegalStateException("Failed to process security incident", ex);
        }
    }

    private String normalizePayload(String payload) {
        if (payload == null) {
            return "";
        }
        return payload.replace("\uFEFF", "").trim();
    }
}
