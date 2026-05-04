package com.obsecuritygateway.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicConfig {

    @Bean
    @ConditionalOnProperty(
            name = "security.audit.kafka-topic-auto-create",
            havingValue = "true",
            matchIfMissing = true
    )
    public NewTopic rawApiLogsTopic(
            @Value("${security.audit.raw-api-logs-topic}") String topicName
    ) {
        return new NewTopic(topicName, 1, (short) 1);
    }
}
