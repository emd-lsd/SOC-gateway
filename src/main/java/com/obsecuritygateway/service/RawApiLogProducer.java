package com.obsecuritygateway.service;

import com.obsecuritygateway.dto.RawApiLogDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class RawApiLogProducer {

    private static final Logger log = LoggerFactory.getLogger(RawApiLogProducer.class);

    private final KafkaTemplate<String, RawApiLogDto> kafkaTemplate;
    private final String topic;

    public RawApiLogProducer(
            KafkaTemplate<String, RawApiLogDto> kafkaTemplate,
            @Value("${security.audit.raw-api-logs-topic:raw-api-logs}") String topic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    public Mono<Void> send(RawApiLogDto event) {
        return Mono.defer(() -> Mono.fromFuture(kafkaTemplate.send(topic, event.tppId(), event)))
                .doOnError(error -> log.warn("Failed to send raw API log event {} to Kafka", event.eventId(), error))
                .onErrorResume(error -> Mono.empty())
                .then();
    }
}
