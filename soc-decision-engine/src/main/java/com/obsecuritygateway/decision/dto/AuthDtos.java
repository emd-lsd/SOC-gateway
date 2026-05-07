package com.obsecuritygateway.decision.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {
    }

    public record CurrentUserResponse(
            UUID id,
            String username,
            String role,
            String createdAt
    ) {
    }

    public record LoginResponse(
            String token,
            String tokenType,
            long expiresInSeconds,
            CurrentUserResponse user
    ) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 100) String username,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotBlank @Pattern(regexp = "ADMIN|OPERATOR") String role
    ) {
    }
}
