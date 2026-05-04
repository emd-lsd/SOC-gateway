package com.obsecuritygateway.service;

import com.obsecuritygateway.dto.RawApiLogDto;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RawApiLogProducerTest {

    private final KafkaTemplate<String, RawApiLogDto> kafkaTemplate = mock(KafkaTemplate.class);
    private final RawApiLogProducer producer = new RawApiLogProducer(kafkaTemplate, "raw-api-logs");

    @Test
    void sendsEventToConfiguredTopicUsingTppIdAsKey() {
        RawApiLogDto event = event("client_A");
        SendResult<String, RawApiLogDto> sendResult = mock(SendResult.class);
        when(kafkaTemplate.send("raw-api-logs", "client_A", event))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        StepVerifier.create(producer.send(event))
                .verifyComplete();

        verify(kafkaTemplate).send("raw-api-logs", "client_A", event);
    }

    @Test
    void suppressesSynchronousKafkaSendFailures() {
        RawApiLogDto event = event("client_B");
        when(kafkaTemplate.send("raw-api-logs", "client_B", event))
                .thenThrow(new IllegalStateException("Kafka is unavailable"));

        StepVerifier.create(producer.send(event))
                .verifyComplete();

        verify(kafkaTemplate).send("raw-api-logs", "client_B", event);
    }

    @Test
    void suppressesAsynchronousKafkaSendFailures() {
        RawApiLogDto event = event("client_C");
        CompletableFuture<SendResult<String, RawApiLogDto>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new IllegalStateException("Kafka rejected message"));
        when(kafkaTemplate.send("raw-api-logs", "client_C", event))
                .thenReturn(failedFuture);

        StepVerifier.create(producer.send(event))
                .verifyComplete();

        verify(kafkaTemplate).send("raw-api-logs", "client_C", event);
    }

    private RawApiLogDto event(String tppId) {
        return new RawApiLogDto(
                UUID.randomUUID(),
                Instant.parse("2026-05-04T19:28:37.285937900Z"),
                tppId,
                "GET",
                "/api/v1/accounts/123",
                200
        );
    }
}
