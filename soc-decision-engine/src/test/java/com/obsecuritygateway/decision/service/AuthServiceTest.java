package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.entity.RoleEntity;
import com.obsecuritygateway.decision.entity.UserEntity;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    @Test
    void loginReturnsTokenAndCurrentUser() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        UserService userService = mock(UserService.class);
        JwtService jwtService = mock(JwtService.class);
        UserEntity user = user("operator", "OPERATOR", passwordEncoder.encode("operator123"));
        when(userService.findByUsername("operator")).thenReturn(user);
        when(jwtService.issue(user)).thenReturn("signed-token");
        when(jwtService.tokenTtlSeconds()).thenReturn(3600L);

        AuthService authService = new AuthService(userService, passwordEncoder, jwtService);

        var response = authService.login("operator", "operator123");

        assertThat(response.token()).isEqualTo("signed-token");
        assertThat(response.user().username()).isEqualTo("operator");
        assertThat(response.user().role()).isEqualTo("OPERATOR");
    }

    @Test
    void loginRejectsInvalidPassword() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        UserService userService = mock(UserService.class);
        UserEntity user = user("operator", "OPERATOR", passwordEncoder.encode("operator123"));
        when(userService.findByUsername("operator")).thenReturn(user);

        AuthService authService = new AuthService(userService, passwordEncoder, mock(JwtService.class));

        assertThatThrownBy(() -> authService.login("operator", "wrong"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private UserEntity user(String username, String roleName, String passwordHash) {
        RoleEntity role = new RoleEntity();
        role.setName(roleName);
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setUsername(username);
        user.setPasswordHash(passwordHash);
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        return user;
    }
}
