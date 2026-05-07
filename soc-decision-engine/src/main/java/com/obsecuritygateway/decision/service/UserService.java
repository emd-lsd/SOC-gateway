package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.dto.AuthDtos;
import com.obsecuritygateway.decision.entity.RoleEntity;
import com.obsecuritygateway.decision.entity.UserEntity;
import com.obsecuritygateway.decision.repository.RoleRepository;
import com.obsecuritygateway.decision.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserEntity findByUsername(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.CurrentUserResponse> listUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "username")).stream()
                .map(UserService::toResponse)
                .toList();
    }

    @Transactional
    public UserEntity createUser(String username, String password, String role) {
        String normalizedUsername = username.trim();
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new IllegalArgumentException("Username already exists");
        }
        RoleEntity roleEntity = roleRepository.findByName(normalizeRole(role))
                .orElseThrow(() -> new IllegalArgumentException("Role not found"));
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setUsername(normalizedUsername);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(roleEntity);
        user.setCreatedAt(Instant.now());
        return userRepository.save(user);
    }

    public static AuthDtos.CurrentUserResponse toResponse(UserEntity user) {
        return new AuthDtos.CurrentUserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole().getName(),
                user.getCreatedAt().toString()
        );
    }

    private String normalizeRole(String role) {
        return role.trim().toUpperCase(Locale.ROOT);
    }
}
