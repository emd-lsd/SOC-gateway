package com.obsecuritygateway.flink.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountIdExtractorTest {

    private final AccountIdExtractor extractor = new AccountIdExtractor();

    @Test
    void extractsAccountIdFromGatewayEndpoint() {
        assertEquals("123", extractor.extract("/api/v1/accounts/123").orElseThrow());
    }

    @Test
    void extractsAccountIdWhenQueryStringExists() {
        assertEquals("123", extractor.extract("/api/v1/accounts/123?limit=10").orElseThrow());
    }

    @Test
    void ignoresUnsupportedEndpoint() {
        assertTrue(extractor.extract("/api/v1/payments/123").isEmpty());
    }
}
