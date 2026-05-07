package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.AuthDtos;
import com.obsecuritygateway.decision.entity.UserEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthDtos.LoginResponse login(String username, String password) {
        UserEntity user = userService.findByUsername(username);
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid credentials");
        }
        return new AuthDtos.LoginResponse(
                jwtService.issue(user),
                "Bearer",
                jwtService.tokenTtlSeconds(),
                UserService.toResponse(user)
        );
    }
}
