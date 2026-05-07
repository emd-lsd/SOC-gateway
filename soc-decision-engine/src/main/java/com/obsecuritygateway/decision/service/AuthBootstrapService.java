package com.obsecuritygateway.decision.service;

import com.obsecuritygateway.decision.config.AuthProperties;
import com.obsecuritygateway.decision.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AuthBootstrapService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AuthBootstrapService.class);

    private final AuthProperties properties;
    private final UserRepository userRepository;
    private final UserService userService;

    public AuthBootstrapService(AuthProperties properties, UserRepository userRepository, UserService userService) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.bootstrapEnabled()) {
            return;
        }
        createIfMissing(properties.adminUsername(), properties.adminPassword(), "ADMIN");
        createIfMissing(properties.operatorUsername(), properties.operatorPassword(), "OPERATOR");
    }

    private void createIfMissing(String username, String password, String role) {
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            return;
        }
        userService.createUser(username, password, role);
        log.warn("Bootstrap SOC user created: username={}, role={}. Change default credentials for non-local usage.", username, role);
    }
}
