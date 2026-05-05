package com.obsecuritygateway.flink.util;

import com.obsecuritygateway.flink.model.EnrichedApiLogEvent;
import com.obsecuritygateway.flink.model.RawApiLogEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawApiLogEventEnricherTest {

    @Test
    void enrichesValidSuccessfulAccountEvent() {
        RawApiLogEvent rawEvent = new RawApiLogEvent("event-1", Instant.parse("2026-05-05T10:00:00Z"),
                "client_A", "GET", "/api/v1/accounts/42", 200);

        Optional<EnrichedApiLogEvent> result = new RawApiLogEventEnricher(true).enrich(rawEvent);

        assertTrue(result.isPresent());
        assertEquals("42", result.orElseThrow().getAccountId());
    }

    @Test
    void ignoresBlockedResponsesWhenConfigured() {
        RawApiLogEvent rawEvent = new RawApiLogEvent("event-1", Instant.parse("2026-05-05T10:00:00Z"),
                "client_A", "GET", "/api/v1/accounts/42", 403);

        assertTrue(new RawApiLogEventEnricher(true).enrich(rawEvent).isEmpty());
    }

    @Test
    void canKeepBlockedResponsesWhenConfigured() {
        RawApiLogEvent rawEvent = new RawApiLogEvent("event-1", Instant.parse("2026-05-05T10:00:00Z"),
                "client_A", "GET", "/api/v1/accounts/42", 403);

        assertTrue(new RawApiLogEventEnricher(false).enrich(rawEvent).isPresent());
    }
}
