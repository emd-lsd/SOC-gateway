package com.obsecuritygateway.flink.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnomalyDetectorConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsDefaultsFromApplicationYaml() {
        AnomalyDetectorConfig config = AnomalyDetectorConfig.fromArgs(new String[0]);

        assertEquals("localhost:9094", config.getBootstrapServers());
        assertEquals(1, config.getParallelism());
        assertEquals(Duration.ofSeconds(5), config.getCheckpointInterval());
        assertEquals("raw-api-logs", config.getInputTopic());
        assertEquals("security-incidents", config.getOutputTopic());
        assertEquals("latest", config.getStartingOffsets());
        assertEquals(Duration.ofMinutes(5), config.getWindowSize());
        assertEquals(Duration.ofMinutes(1), config.getWindowSlide());
        assertEquals(Duration.ofHours(6), config.getStateTtl());
        assertEquals(60, config.getHistoryCapacity());
        assertEquals(5, config.getMinHistoryWindows());
        assertEquals(3.5, config.getThreshold());
        assertEquals("info", config.getLogLevel());
    }

    @Test
    void commandLineOverridesYamlValues() throws Exception {
        Path configPath = writeConfig("""
                flink-anomaly-detector:
                  runtime:
                    parallelism: 2
                    checkpoint-interval: "PT3S"
                  kafka:
                    bootstrap-servers: "kafka:9092"
                    input-topic: "custom-in"
                    output-topic: "custom-out"
                    group-id: "custom-group"
                    starting-offsets: "earliest"
                  window:
                    size: "PT10S"
                    slide: "PT5S"
                    watermark-out-of-orderness: "PT2S"
                  state:
                    ttl: "PT1H"
                    history-capacity: 10
                    min-history-windows: 4
                  detection:
                    threshold: 4.0
                    min-absolute-increase: 7.0
                    max-recent-endpoints: 5
                    successful-responses-only: false
                """);

        AnomalyDetectorConfig config = AnomalyDetectorConfig.fromArgs(new String[]{
                "--config=" + configPath,
                "--parallelism=1",
                "--bootstrap-servers=localhost:9094",
                "--window-size=PT30S",
                "--threshold=3.5",
                "--log-level=debug"
        });

        assertEquals("localhost:9094", config.getBootstrapServers());
        assertEquals(1, config.getParallelism());
        assertEquals(Duration.ofSeconds(3), config.getCheckpointInterval());
        assertEquals("custom-in", config.getInputTopic());
        assertEquals("custom-out", config.getOutputTopic());
        assertEquals("earliest", config.getStartingOffsets());
        assertEquals(Duration.ofSeconds(30), config.getWindowSize());
        assertEquals(Duration.ofSeconds(5), config.getWindowSlide());
        assertEquals(10, config.getHistoryCapacity());
        assertEquals(4, config.getMinHistoryWindows());
        assertEquals(3.5, config.getThreshold());
        assertEquals(7.0, config.getMinAbsoluteIncrease());
        assertEquals(5, config.getMaxRecentEndpoints());
        assertEquals("debug", config.getLogLevel());
        assertFalse(config.isSuccessfulResponsesOnly());
    }

    @Test
    void rejectsUnsupportedLogLevel() {
        assertThrows(
                IllegalArgumentException.class,
                () -> AnomalyDetectorConfig.fromArgs(new String[]{"--log-level=verbose"})
        );
    }

    private Path writeConfig(String content) throws Exception {
        Path configPath = tempDir.resolve("application-test.yaml");
        Files.writeString(configPath, content);
        return configPath;
    }
}
