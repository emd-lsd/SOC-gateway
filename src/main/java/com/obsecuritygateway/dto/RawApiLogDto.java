package com.obsecuritygateway.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.UUID;

public record RawApiLogDto(
        @JsonProperty("event_id")
        UUID eventId,

        @JsonProperty("timestamp")
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant timestamp,

        @JsonProperty("tpp_id")
        String tppId,

        @JsonProperty("http_method")
        String httpMethod,

        @JsonProperty("endpoint")
        String endpoint,

        @JsonProperty("response_status")
        int responseStatus
) {
}
