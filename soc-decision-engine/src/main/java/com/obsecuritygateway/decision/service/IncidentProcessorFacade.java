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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

@Service
public class IncidentProcessorFacade {

    private static final Logger log = LoggerFactory.getLogger(IncidentProcessorFacade.class);

    private static final String OUTPUT_SCHEMA = """
            {
              "risk_level": "LOW|MEDIUM|HIGH|CRITICAL",
              "confidence_score": 0.0,
              "attack_type": "BOLA|BFLA|RATE_ABUSE|UNKNOWN",
              "recommended_action": "ALLOW|MONITOR|MANUAL_REVIEW|IMMEDIATE_BLOCK",
              "block_ttl_seconds": 3600,
              "reasoning_text": "technical explanation in Russian",
              "reasoning_summary": "short SOC operator friendly summary in Russian",
              "operator_note": "recommended SOC follow-up in Russian"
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
        log.info(
                "Security incident accepted for decisioning: incident_id={}, tpp_id={}, metric={}, current_value={}, robust_z_score={}, status={}",
                incident.getIncidentId(),
                incident.getTpp().getClientId(),
                incident.getTrippedMetric(),
                incident.getCurrentWindowValue(),
                incident.getCalculatedRobustZScore(),
                incident.getStatus()
        );
        auditService.logSystemAction(incident, incident.getTpp(), AuditAction.INCIDENT_RECEIVED, "Incident received from Kafka", Map.of(
                "incident_id", incident.getIncidentId(),
                "tpp_id", incident.getTpp().getClientId()
        ));

        try {
            PromptStrategy strategy = promptStrategyResolver.resolve(incident);
            IncidentPromptContext context = strategy.buildContext(incident);
            String prompt = strategy.buildPrompt(context, OUTPUT_SCHEMA);
            log.info(
                    "Decision evaluation started: incident_id={}, tpp_id={}, strategy={}, provider={}, model={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    strategy.getClass().getSimpleName(),
                    decisionClientRouter.providerName(),
                    decisionClientRouter.modelName()
            );
            log.debug("Decision prompt prepared: incident_id={}, prompt_chars={}", incident.getIncidentId(), prompt.length());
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
            log.info(
                    "Decision verdict saved: incident_id={}, tpp_id={}, risk_level={}, confidence={}, attack_type={}, recommended_action={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    savedVerdict.getRiskLevel(),
                    savedVerdict.getConfidenceScore(),
                    savedVerdict.getAttackType(),
                    savedVerdict.getRecommendedAction()
            );
            Optional<AutomatedResponseEntity> response = automatedResponseService.createForVerdict(incident, savedVerdict);
            notificationService.publishIncidentProcessed(incident, savedVerdict, response.orElse(null));
            log.debug(
                    "Incident processing completed: incident_id={}, tpp_id={}, response_created={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    response.isPresent()
            );
        } catch (RuntimeException ex) {
            incidentService.updateStatus(incident, IncidentStatus.LLM_FAILED);
            log.warn(
                    "Decision processing failed: incident_id={}, tpp_id={}, error={}",
                    incident.getIncidentId(),
                    incident.getTpp().getClientId(),
                    ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()
            );
            auditService.logSystemAction(incident, incident.getTpp(), AuditAction.INCIDENT_COMMENTED, "Decision processing failed", Map.of(
                    "error", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()
            ));
            throw ex;
        }
    }
}
