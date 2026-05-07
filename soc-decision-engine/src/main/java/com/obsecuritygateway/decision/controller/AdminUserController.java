package com.obsecuritygateway.decision.controller;

import com.obsecuritygateway.decision.dto.AuthDtos;
import com.obsecuritygateway.decision.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private static final Logger log = LoggerFactory.getLogger(AdminUserController.class);

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<AuthDtos.CurrentUserResponse> list() {
        List<AuthDtos.CurrentUserResponse> users = userService.listUsers();
        log.info("SOC users loaded: count={}", users.size());
        return users;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.CurrentUserResponse create(@Valid @RequestBody AuthDtos.CreateUserRequest request) {
        try {
            var user = userService.createUser(request.username(), request.password(), request.role());
            log.info("SOC user created by admin endpoint: username={}, role={}", user.getUsername(), user.getRole().getName());
            return UserService.toResponse(user);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage());
        }
    }
}
