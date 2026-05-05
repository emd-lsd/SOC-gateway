package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.config.SocDecisionProperties;

import java.time.Duration;

final class SocDecisionPropertiesFactory {

    private SocDecisionPropertiesFactory() {
    }

    static SocDecisionProperties defaults() {
        SocDecisionProperties properties = new SocDecisionProperties();
        properties.getDecision().setBlockTtl(Duration.ofHours(1));
        properties.getDecision().setCriticalZScore(3.5);
        properties.getDecision().setMinUniqueAccountsIncrease(10.0);
        properties.getDecision().setBlockMinConfidence(0.90);
        properties.getMockLlm().setCriticalConfidence(0.95);
        properties.getMockLlm().setMediumConfidence(0.70);
        properties.getMockLlm().setEnabledDelay(Duration.ZERO);
        return properties;
    }
}
