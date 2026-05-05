package com.obsecuritygateway.flink.util;

import com.obsecuritygateway.flink.model.EnrichedApiLogEvent;
import com.obsecuritygateway.flink.model.RawApiLogEvent;

import java.io.Serializable;
import java.util.Optional;

public class RawApiLogEventEnricher implements Serializable {

    private static final long serialVersionUID = 1L;

    private final AccountIdExtractor accountIdExtractor = new AccountIdExtractor();
    private final boolean successfulResponsesOnly;

    public RawApiLogEventEnricher(boolean successfulResponsesOnly) {
        this.successfulResponsesOnly = successfulResponsesOnly;
    }

    public Optional<EnrichedApiLogEvent> enrich(RawApiLogEvent event) {
        if (event == null || isBlank(event.getTppId()) || event.getTimestamp() == null) {
            return Optional.empty();
        }
        if (successfulResponsesOnly && (event.getResponseStatus() < 200 || event.getResponseStatus() >= 300)) {
            return Optional.empty();
        }

        return accountIdExtractor.extract(event.getEndpoint())
                .map(accountId -> new EnrichedApiLogEvent(event, accountId));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
