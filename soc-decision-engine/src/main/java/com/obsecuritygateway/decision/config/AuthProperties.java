package com.obsecuritygateway.decision.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "soc.auth")
public record AuthProperties(
        String jwtSecret,
        Duration tokenTtl,
        boolean bootstrapEnabled,
        String adminUsername,
        String adminPassword,
        String operatorUsername,
        String operatorPassword
) {
}
