package com.obsecuritygateway.decision.dto;

import java.time.Instant;

public record ApiErrorResponse(
        String path,
        int status,
        String error,
        String message,
        String timestamp
) {

    public static ApiErrorResponse of(String path, int status, String error, String message) {
        return new ApiErrorResponse(path, status, error, message, Instant.now().toString());
    }
}
