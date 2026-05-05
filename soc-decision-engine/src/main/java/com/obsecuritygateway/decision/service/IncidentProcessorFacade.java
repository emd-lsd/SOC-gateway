package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.dto.DecisionEvaluationResult;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import com.obsecuritygateway.decision.dto.SecurityIncidentEvent;
import com.obsecuritygateway.decision.entity.AiVerdictEntity;
import com.obsecuritygateway.decision.entity.AutomatedResponseEntity;
import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AuditAction;
import com.obsecuritygateway.decision.enums.IncidentStatus;
import com.obsecuritygateway.decision.notification.IncidentNotificationService;
import com.obsecuritygateway.decision.service.client.DecisionClientRouter;
import com.obsecuritygateway.decision.service.prompt.PromptStrategy;
import com.obsecuritygateway.decision.service.prompt.PromptStrategyResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

@Service
public class IncidentProcessorFacade {

    private static final String OUTPUT_SCHEMA = """
            {
              "risk_level": "LOW|MEDIUM|HIGH|CRITICAL",
              "confidence_score": 0.0,
              "attack_type": "BOLA|BFLA|RATE_ABUSE|UNKNOWN",
              "recommended_action": "ALLOW|MONITOR|MANUAL_REVIEW|IMMEDIATE_BLOCK",
              "block_ttl_seconds": 3600,
              "reasoning_text": "short technical explanation",
              "reasoning_summary": "operator friendly summary",
              "operator_note": "recommended SOC follow-up"
            }
            """;

    private final IncidentService incidentService;
    private final PromptStrategyResolver promptStrategyResolver;
    private final DecisionClientRouter decisionClientRouter;
    private final AiVerdictService aiVerdictService;
    private final AutomatedResponseService automatedResponseService;
    private final AiVerdictValidator aiVerdictValidator;
    private final AuditService auditService;
    private final IncidentNotificationService notificationService;
    private final ObjectMapper objectMapper;

    public IncidentProcessorFacade(IncidentService incidentService,
                                   PromptStrategyResolver promptStrategyResolver,
                                   DecisionClientRouter decisionClientRouter,
                                   AiVerdictService aiVerdictService,
                                   AutomatedResponseService automatedResponseService,
                                   AiVerdictValidator aiVerdictValidator,
                                   AuditService auditService,
                                   IncidentNotificationService notificationService,
                                   ObjectMapper objectMapper) {
        this.incidentService = incidentService;
        this.promptStrategyResolver = promptStrategyResolver;
        this.decisionClientRouter = decisionClientRouter;
        this.aiVerdictService = aiVerdictService;
        this.automatedResponseService = automatedResponseService;
        this.aiVerdictValidator = aiVerdictValidator;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void process(SecurityIncidentEvent event) {
        IncidentEntity incident = incidentService.saveIfNew(event);
        auditService.logSystemAction(incident, incident.getTpp(), AuditAction.INCIDENT_RECEIVED, "Incident received from Kafka", Map.of(
                "incident_id", incident.getIncidentId(),
                "tpp_id", incident.getTpp().getClientId()
        ));

        try {
            PromptStrategy strategy = promptStrategyResolver.resolve(incident);
            IncidentPromptContext context = strategy.buildContext(incident);
            String prompt = strategy.buildPrompt(context, OUTPUT_SCHEMA);
            var verdict = decisionClientRouter.analyze(context, prompt);
            aiVerdictValidator.validate(verdict);
            DecisionEvaluationResult result = new DecisionEvaluationResult(
                    verdict,
                    decisionClientRouter.providerName(),
                    decisionClientRouter.modelName(),
                    prompt,
                    objectMapper.valueToTree(verdict)
            );

            AiVerdictEntity savedVerdict = aiVerdictService.saveIfAbsent(incident, result);
            Optional<AutomatedResponseEntity> response = automatedResponseService.createForVerdict(incident, savedVerdict);
            notificationService.publishIncidentProcessed(incident, savedVerdict, response.orElse(null));
        } catch (RuntimeException ex) {
            incidentService.updateStatus(incident, IncidentStatus.LLM_FAILED);
            auditService.logSystemAction(incident, incident.getTpp(), AuditAction.INCIDENT_COMMENTED, "Decision processing failed", Map.of(
                    "error", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()
            ));
            throw ex;
        }
    }
}
