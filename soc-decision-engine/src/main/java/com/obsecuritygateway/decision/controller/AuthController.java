package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.AuthDtos;
import com.obsecuritygateway.decision.service.AuthService;
import com.obsecuritygateway.decision.service.JwtService;
import com.obsecuritygateway.decision.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        try {
            AuthDtos.LoginResponse response = authService.login(request.username(), request.password());
            log.info("SOC user authenticated: username={}, role={}", response.user().username(), response.user().role());
            return response;
        } catch (IllegalArgumentException exception) {
            log.warn("SOC login failed: username={}", request.username());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
    }

    @GetMapping("/me")
    public AuthDtos.CurrentUserResponse me(@AuthenticationPrincipal JwtService.JwtPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return UserService.toResponse(userService.findByUsername(principal.username()));
    }
}
