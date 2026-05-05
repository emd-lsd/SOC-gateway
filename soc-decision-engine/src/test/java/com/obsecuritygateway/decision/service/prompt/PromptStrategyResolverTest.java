package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.entity.IncidentEntity;
import com.obsecuritygateway.decision.enums.AttackType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class PromptStrategyResolverTest {

    @Test
    void resolvesBolaMetricToBolaStrategy() {
        PromptStrategyResolver resolver = new PromptStrategyResolver(List.of(
                new BolaPromptStrategy(),
                new BflaPromptStrategy(),
                new DefaultPromptStrategy()
        ));
        IncidentEntity incident = new IncidentEntity();
        incident.setTrippedMetric(PromptStrategyResolver.UNIQUE_ACCOUNT_IDS_COUNT);

        PromptStrategy strategy = resolver.resolve(incident);

        assertInstanceOf(BolaPromptStrategy.class, strategy);
        assertEquals(AttackType.BOLA, resolver.detectAttackType(incident.getTrippedMetric()));
    }

    @Test
    void resolvesUnknownMetricToDefaultStrategy() {
        PromptStrategyResolver resolver = new PromptStrategyResolver(List.of(
                new BolaPromptStrategy(),
                new BflaPromptStrategy(),
                new DefaultPromptStrategy()
        ));
        IncidentEntity incident = new IncidentEntity();
        incident.setTrippedMetric("UnknownMetric");

        assertInstanceOf(DefaultPromptStrategy.class, resolver.resolve(incident));
    }
}
