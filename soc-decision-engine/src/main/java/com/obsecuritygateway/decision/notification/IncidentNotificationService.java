package com.obsecuritygateway.decision.notification;

import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.AutomatedResponseEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class IncidentNotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    public IncidentNotificationService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publishIncidentProcessed(IncidentEntity incident, AiVerdictEntity verdict, AutomatedResponseEntity response) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", response == null ? "INCIDENT_VERDICT_READY" : "INCIDENT_" + response.getStatus().name());
        payload.put("incident_id", incident.getIncidentId());
        payload.put("tpp_id", incident.getTpp().getClientId());
        payload.put("risk_level", verdict.getRiskLevel().name());
        payload.put("recommended_action", verdict.getRecommendedAction().name());
        payload.put("created_at", Instant.now().toString());
        messagingTemplate.convertAndSend("/topic/incidents", (Object) payload);
    }
}
