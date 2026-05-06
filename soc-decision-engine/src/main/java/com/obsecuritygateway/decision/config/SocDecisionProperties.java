package com.obsecuritygateway.decision.config;

import com.obsecuritygateway.decision.enums.RiskLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "soc")
public class SocDecisionProperties {

    private final Decision decision = new Decision();
    private final Kafka kafka = new Kafka();
    private final Redis redis = new Redis();
    private final Llm llm = new Llm();
    private final MockLlm mockLlm = new MockLlm();

    public Decision getDecision() {
        return decision;
    }

    public Kafka getKafka() {
        return kafka;
    }

    public Redis getRedis() {
        return redis;
    }

    public Llm getLlm() {
        return llm;
    }

    public MockLlm getMockLlm() {
        return mockLlm;
    }

    public static class Decision {
        @NotBlank
        private String mode = "mock-llm";
        private RiskLevel blockThresholdRisk = RiskLevel.CRITICAL;
        private double blockMinConfidence = 0.90;
        private Duration blockTtl = Duration.ofHours(1);
        private boolean failOpenOnLlmError;
        private boolean requireHumanApprovalForBlock;
        private double criticalZScore = 3.5;
        private double minUniqueAccountsIncrease = 10.0;

        public String getMode() {
            return mode;
        }

        public void setMode(String mode) {
            this.mode = mode;
        }

        public RiskLevel getBlockThresholdRisk() {
            return blockThresholdRisk;
        }

        public void setBlockThresholdRisk(RiskLevel blockThresholdRisk) {
            this.blockThresholdRisk = blockThresholdRisk;
        }

        public double getBlockMinConfidence() {
            return blockMinConfidence;
        }

        public void setBlockMinConfidence(double blockMinConfidence) {
            this.blockMinConfidence = blockMinConfidence;
        }

        public Duration getBlockTtl() {
            return blockTtl;
        }

        public void setBlockTtl(Duration blockTtl) {
            this.blockTtl = blockTtl;
        }

        public boolean isFailOpenOnLlmError() {
            return failOpenOnLlmError;
        }

        public void setFailOpenOnLlmError(boolean failOpenOnLlmError) {
            this.failOpenOnLlmError = failOpenOnLlmError;
        }

        public boolean isRequireHumanApprovalForBlock() {
            return requireHumanApprovalForBlock;
        }

        public void setRequireHumanApprovalForBlock(boolean requireHumanApprovalForBlock) {
            this.requireHumanApprovalForBlock = requireHumanApprovalForBlock;
        }

        public double getCriticalZScore() {
            return criticalZScore;
        }

        public void setCriticalZScore(double criticalZScore) {
            this.criticalZScore = criticalZScore;
        }

        public double getMinUniqueAccountsIncrease() {
            return minUniqueAccountsIncrease;
        }

        public void setMinUniqueAccountsIncrease(double minUniqueAccountsIncrease) {
            this.minUniqueAccountsIncrease = minUniqueAccountsIncrease;
        }
    }

    public static class Kafka {
        @NotBlank
        private String incidentsTopic = "security-incidents";
        private boolean consumerEnabled = true;

        public String getIncidentsTopic() {
            return incidentsTopic;
        }

        public void setIncidentsTopic(String incidentsTopic) {
            this.incidentsTopic = incidentsTopic;
        }

        public boolean isConsumerEnabled() {
            return consumerEnabled;
        }

        public void setConsumerEnabled(boolean consumerEnabled) {
            this.consumerEnabled = consumerEnabled;
        }
    }

    public static class Redis {
        @NotBlank
        private String blockKeyPrefix = "block:tpp:";

        public String getBlockKeyPrefix() {
            return blockKeyPrefix;
        }

        public void setBlockKeyPrefix(String blockKeyPrefix) {
            this.blockKeyPrefix = blockKeyPrefix;
        }
    }

    public static class Llm {
        @NotBlank
        private String provider = "openai-compatible";
        @NotBlank
        private String baseUrl = "https://api.groq.com/openai/v1";
        @NotBlank
        private String model = "llama-3.3-70b-versatile";
        private String apiKey = "";
        private Duration timeout = Duration.ofSeconds(20);
        private double temperature = 0.0;
        private long maxCompletionTokens = 700;
        private String referer = "http://localhost";
        private String title = "ob-security-gateway";

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }

        public double getTemperature() {
            return temperature;
        }

        public void setTemperature(double temperature) {
            this.temperature = temperature;
        }

        public long getMaxCompletionTokens() {
            return maxCompletionTokens;
        }

        public void setMaxCompletionTokens(long maxCompletionTokens) {
            this.maxCompletionTokens = maxCompletionTokens;
        }

        public String getReferer() {
            return referer;
        }

        public void setReferer(String referer) {
            this.referer = referer;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }
    }

    public static class MockLlm {
        private Duration enabledDelay = Duration.ofMillis(200);
        private double criticalConfidence = 0.95;
        private double mediumConfidence = 0.70;

        public Duration getEnabledDelay() {
            return enabledDelay;
        }

        public void setEnabledDelay(Duration enabledDelay) {
            this.enabledDelay = enabledDelay;
        }

        public double getCriticalConfidence() {
            return criticalConfidence;
        }

        public void setCriticalConfidence(double criticalConfidence) {
            this.criticalConfidence = criticalConfidence;
        }

        public double getMediumConfidence() {
            return mediumConfidence;
        }

        public void setMediumConfidence(double mediumConfidence) {
            this.mediumConfidence = mediumConfidence;
        }
    }
}
