package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.dto.RuntimeSettingsResponse;
import com.obsecuritygateway.decision.dto.RuntimeSettingsResponse.RuntimeSettingItem;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final SocDecisionProperties properties;

    public SettingsController(SocDecisionProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/runtime")
    public RuntimeSettingsResponse runtime() {
        return new RuntimeSettingsResponse(List.of(
                item("Decision Engine", "Режим принятия решений", properties.getDecision().getMode(), "soc.decision.mode", false, "Изменяется через конфигурацию запуска"),
                item("Decision Engine", "TTL блокировки", properties.getDecision().getBlockTtl().toString(), "soc.decision.block-ttl", false, "Применяется к новым блокировкам"),
                item("Decision Engine", "Порог риска", properties.getDecision().getBlockThresholdRisk().name(), "soc.decision.block-threshold-risk", false, "Минимальный risk level для блокировки"),
                item("Decision Engine", "Минимальная уверенность", String.valueOf(properties.getDecision().getBlockMinConfidence()), "soc.decision.block-min-confidence", false, "Ниже порога блокировка не выполняется"),
                item("Decision Engine", "Human approval", String.valueOf(properties.getDecision().isRequireHumanApprovalForBlock()), "soc.decision.require-human-approval-for-block", false, "Если true, оператор подтверждает блокировку во фронте"),
                item("Decision Engine", "Critical Z-Score", String.valueOf(properties.getDecision().getCriticalZScore()), "soc.decision.critical-z-score", false, "Используется rule-based/mock логикой"),
                item("Decision Engine", "Min unique accounts increase", String.valueOf(properties.getDecision().getMinUniqueAccountsIncrease()), "soc.decision.min-unique-accounts-increase", false, "Минимальный абсолютный прирост"),
                item("Kafka", "Topic инцидентов", properties.getKafka().getIncidentsTopic(), "soc.kafka.incidents-topic", false, "Источник событий от Flink"),
                item("Kafka", "Consumer enabled", String.valueOf(properties.getKafka().isConsumerEnabled()), "soc.kafka.consumer-enabled", false, "Можно отключить consumer для локальных тестов"),
                item("Redis", "Префикс ключа блокировки", properties.getRedis().getBlockKeyPrefix(), "soc.redis.block-key-prefix", false, "Gateway проверяет ключ block:tpp:{client_id}"),
                item("LLM", "Provider", properties.getLlm().getProvider(), "soc.llm.provider", false, "OpenAI-compatible provider"),
                item("LLM", "Base URL", properties.getLlm().getBaseUrl(), "soc.llm.base-url", false, "Адрес внешнего API"),
                item("LLM", "Model", properties.getLlm().getModel(), "soc.llm.model", false, "Модель для режима llm"),
                item("LLM", "API key", properties.getLlm().getApiKey() == null || properties.getLlm().getApiKey().isBlank() ? "not configured" : "configured", "soc.llm.api-key", false, "Секрет не возвращается во фронт"),
                item("LLM", "Timeout", properties.getLlm().getTimeout().toString(), "soc.llm.timeout", false, "Таймаут обращения к provider")
        ));
    }

    private static RuntimeSettingItem item(String group, String name, String value, String source, boolean editable, String note) {
        return new RuntimeSettingItem(group, name, value, source, editable, note);
    }
}
