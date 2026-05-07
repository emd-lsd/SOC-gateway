package com.obsecuritygateway.decision.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.obsecuritygateway.decision.config.AuthProperties;
import com.obsecuritygateway.decision.entity.RoleEntity;
import com.obsecuritygateway.decision.entity.UserEntity;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    @Test
    void issuesAndParsesSignedToken() {
        JwtService jwtService = new JwtService(properties(), new ObjectMapper());
        UserEntity user = user("admin", "ADMIN");

        String token = jwtService.issue(user);
        JwtService.JwtPrincipal principal = jwtService.parse(token);

        assertThat(principal.id()).isEqualTo(user.getId());
        assertThat(principal.username()).isEqualTo("admin");
        assertThat(principal.role()).isEqualTo("ADMIN");
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = new JwtService(properties(), new ObjectMapper());
        String token = jwtService.issue(user("operator", "OPERATOR"));

        assertThatThrownBy(() -> jwtService.parse(token + "x"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private AuthProperties properties() {
        return new AuthProperties(
                "test-secret-test-secret-test-secret",
                Duration.ofHours(1),
                false,
                "admin",
                "admin123",
                "operator",
                "operator123"
        );
    }

    private UserEntity user(String username, String roleName) {
        RoleEntity role = new RoleEntity();
        role.setName(roleName);
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setUsername(username);
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        return user;
    }
}
