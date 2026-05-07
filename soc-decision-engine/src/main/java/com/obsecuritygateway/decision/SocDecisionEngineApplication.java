package com.obsecuritygateway.decision;

import com.obsecuritygateway.decision.config.AuthProperties;
import com.obsecuritygateway.decision.config.SocDecisionProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({SocDecisionProperties.class, AuthProperties.class})
public class SocDecisionEngineApplication {

    public static void main(String[] args) {
        SpringApplication.run(SocDecisionEngineApplication.class, args);
    }
}
