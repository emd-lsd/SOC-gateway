package com.obsecuritygateway.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RawApiLogDtoTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Test
    void serializesUsingKafkaContractFieldNamesAndIsoTimestamp() throws Exception {
        RawApiLogDto event = new RawApiLogDto(
                UUID.fromString("0105b236-d3f2-45f7-b878-518e77109f5a"),
                Instant.parse("2026-05-04T19:28:37.285937900Z"),
                "client_A",
                "GET",
                "/api/v1/accounts/123",
                200
        );

        String json = objectMapper.writeValueAsString(event);

        assertThat(json).contains("\"event_id\":\"0105b236-d3f2-45f7-b878-518e77109f5a\"");
        assertThat(json).contains("\"timestamp\":\"2026-05-04T19:28:37.285937900Z\"");
        assertThat(json).contains("\"tpp_id\":\"client_A\"");
        assertThat(json).contains("\"http_method\":\"GET\"");
        assertThat(json).contains("\"endpoint\":\"/api/v1/accounts/123\"");
        assertThat(json).contains("\"response_status\":200");
    }
}
