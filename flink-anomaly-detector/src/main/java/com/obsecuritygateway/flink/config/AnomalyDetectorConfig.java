package com.obsecuritygateway.flink.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

public class AnomalyDetectorConfig implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String DEFAULT_CONFIG_RESOURCE = "/application.yaml";
    private static final String ROOT_PROPERTY = "flink-anomaly-detector";

    private Duration checkpointInterval = Duration.ofSeconds(5);
    private int parallelism = 1;
    private String bootstrapServers = "localhost:9094";
    private String inputTopic = "raw-api-logs";
    private String outputTopic = "security-incidents";
    private String groupId = "flink-anomaly-detector";
    private String startingOffsets = "latest";
    private Duration windowSize = Duration.ofMinutes(5);
    private Duration windowSlide = Duration.ofMinutes(1);
    private Duration watermarkOutOfOrderness = Duration.ofSeconds(10);
    private Duration stateTtl = Duration.ofHours(6);
    private int historyCapacity = 60;
    private int minHistoryWindows = 5;
    private int maxRecentEndpoints = 20;
    private double threshold = 3.5;
    private double minAbsoluteIncrease = 10.0;
    private boolean successfulResponsesOnly = true;
    private String logLevel = "info";

    public static AnomalyDetectorConfig fromArgs(String[] args) {
        Map<String, String> options = parseArgs(args);
        AnomalyDetectorConfig config = loadFromYaml(options.get("config"));

        config.applyEnvironmentOverrides();
        config.parallelism = parseInt(options.get("parallelism"), config.parallelism);
        config.bootstrapServers = options.getOrDefault("bootstrap-servers", config.bootstrapServers);
        config.checkpointInterval = parseDuration(options.get("checkpoint-interval"), config.checkpointInterval);
        config.inputTopic = options.getOrDefault("input-topic", config.inputTopic);
        config.outputTopic = options.getOrDefault("output-topic", config.outputTopic);
        config.groupId = options.getOrDefault("group-id", config.groupId);
        config.startingOffsets = options.getOrDefault("starting-offsets", config.startingOffsets);
        config.windowSize = parseDuration(options.get("window-size"), config.windowSize);
        config.windowSlide = parseDuration(options.get("window-slide"), config.windowSlide);
        config.watermarkOutOfOrderness = parseDuration(options.get("watermark-out-of-orderness"), config.watermarkOutOfOrderness);
        config.stateTtl = parseDuration(options.get("state-ttl"), config.stateTtl);
        config.historyCapacity = parseInt(options.get("history-capacity"), config.historyCapacity);
        config.minHistoryWindows = parseInt(options.get("min-history-windows"), config.minHistoryWindows);
        config.maxRecentEndpoints = parseInt(options.get("max-recent-endpoints"), config.maxRecentEndpoints);
        config.threshold = parseDouble(options.get("threshold"), config.threshold);
        config.minAbsoluteIncrease = parseDouble(options.get("min-absolute-increase"), config.minAbsoluteIncrease);
        config.successfulResponsesOnly = parseBoolean(options.get("successful-responses-only"), config.successfulResponsesOnly);
        config.logLevel = options.getOrDefault("log-level", config.logLevel);

        config.validate();
        return config;
    }

    private static AnomalyDetectorConfig loadFromYaml(String configPath) {
        AnomalyDetectorConfig config = new AnomalyDetectorConfig();

        try (InputStream inputStream = openConfig(configPath)) {
            if (inputStream == null) {
                return config;
            }

            JsonNode root = new ObjectMapper(new YAMLFactory()).readTree(inputStream).path(ROOT_PROPERTY);
            if (root.isMissingNode()) {
                return config;
            }

            JsonNode runtime = root.path("runtime");
            config.parallelism = intValue(runtime, "parallelism", config.parallelism);
            config.checkpointInterval = durationValue(runtime, "checkpoint-interval", config.checkpointInterval);

            JsonNode kafka = root.path("kafka");
            config.bootstrapServers = textValue(kafka, "bootstrap-servers", config.bootstrapServers);
            config.inputTopic = textValue(kafka, "input-topic", config.inputTopic);
            config.outputTopic = textValue(kafka, "output-topic", config.outputTopic);
            config.groupId = textValue(kafka, "group-id", config.groupId);
            config.startingOffsets = textValue(kafka, "starting-offsets", config.startingOffsets);

            JsonNode window = root.path("window");
            config.windowSize = durationValue(window, "size", config.windowSize);
            config.windowSlide = durationValue(window, "slide", config.windowSlide);
            config.watermarkOutOfOrderness = durationValue(window, "watermark-out-of-orderness", config.watermarkOutOfOrderness);

            JsonNode state = root.path("state");
            config.stateTtl = durationValue(state, "ttl", config.stateTtl);
            config.historyCapacity = intValue(state, "history-capacity", config.historyCapacity);
            config.minHistoryWindows = intValue(state, "min-history-windows", config.minHistoryWindows);

            JsonNode detection = root.path("detection");
            config.threshold = doubleValue(detection, "threshold", config.threshold);
            config.minAbsoluteIncrease = doubleValue(detection, "min-absolute-increase", config.minAbsoluteIncrease);
            config.maxRecentEndpoints = intValue(detection, "max-recent-endpoints", config.maxRecentEndpoints);
            config.successfulResponsesOnly = booleanValue(detection, "successful-responses-only", config.successfulResponsesOnly);

            JsonNode logging = root.path("logging");
            config.logLevel = textValue(logging, "level", config.logLevel);
            return config;
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot load Flink anomaly detector configuration", e);
        }
    }

    private static InputStream openConfig(String configPath) throws IOException {
        if (configPath != null && !configPath.isBlank()) {
            return Files.newInputStream(Path.of(configPath));
        }
        return AnomalyDetectorConfig.class.getResourceAsStream(DEFAULT_CONFIG_RESOURCE);
    }

    private void applyEnvironmentOverrides() {
        parallelism = parseInt(System.getenv("FLINK_PARALLELISM"), parallelism);
        bootstrapServers = readEnv("FLINK_KAFKA_BOOTSTRAP_SERVERS", bootstrapServers);
        checkpointInterval = parseDuration(System.getenv("FLINK_CHECKPOINT_INTERVAL"), checkpointInterval);
        inputTopic = readEnv("FLINK_INPUT_TOPIC", inputTopic);
        outputTopic = readEnv("FLINK_OUTPUT_TOPIC", outputTopic);
        groupId = readEnv("FLINK_GROUP_ID", groupId);
        startingOffsets = readEnv("FLINK_STARTING_OFFSETS", startingOffsets);
        windowSize = parseDuration(System.getenv("FLINK_WINDOW_SIZE"), windowSize);
        windowSlide = parseDuration(System.getenv("FLINK_WINDOW_SLIDE"), windowSlide);
        watermarkOutOfOrderness = parseDuration(System.getenv("FLINK_WATERMARK_OUT_OF_ORDERNESS"), watermarkOutOfOrderness);
        stateTtl = parseDuration(System.getenv("FLINK_STATE_TTL"), stateTtl);
        historyCapacity = parseInt(System.getenv("FLINK_HISTORY_CAPACITY"), historyCapacity);
        minHistoryWindows = parseInt(System.getenv("FLINK_MIN_HISTORY_WINDOWS"), minHistoryWindows);
        maxRecentEndpoints = parseInt(System.getenv("FLINK_MAX_RECENT_ENDPOINTS"), maxRecentEndpoints);
        threshold = parseDouble(System.getenv("FLINK_DETECTION_THRESHOLD"), threshold);
        minAbsoluteIncrease = parseDouble(System.getenv("FLINK_MIN_ABSOLUTE_INCREASE"), minAbsoluteIncrease);
        successfulResponsesOnly = parseBoolean(System.getenv("FLINK_SUCCESSFUL_RESPONSES_ONLY"), successfulResponsesOnly);
        logLevel = readEnv("FLINK_LOG_LEVEL", logLevel);
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (String arg : args) {
            if (!arg.startsWith("--")) {
                throw new IllegalArgumentException("Unsupported argument format: " + arg);
            }

            int separator = arg.indexOf('=');
            if (separator < 3 || separator == arg.length() - 1) {
                throw new IllegalArgumentException("Expected --key=value argument, got: " + arg);
            }

            options.put(arg.substring(2, separator), arg.substring(separator + 1));
        }
        return options;
    }

    private static String readEnv(String key, String defaultValue) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static Duration parseDuration(String value, Duration defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Duration.parse(value);
    }

    private static int parseInt(String value, int defaultValue) {
        return value == null || value.isBlank() ? defaultValue : Integer.parseInt(value);
    }

    private static double parseDouble(String value, double defaultValue) {
        return value == null || value.isBlank() ? defaultValue : Double.parseDouble(value);
    }

    private static boolean parseBoolean(String value, boolean defaultValue) {
        return value == null || value.isBlank() ? defaultValue : Boolean.parseBoolean(value);
    }

    private static String textValue(JsonNode node, String field, String defaultValue) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.asText().isBlank() ? defaultValue : value.asText();
    }

    private static Duration durationValue(JsonNode node, String field, Duration defaultValue) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.asText().isBlank() ? defaultValue : Duration.parse(value.asText());
    }

    private static int intValue(JsonNode node, String field, int defaultValue) {
        JsonNode value = node.path(field);
        return value.isMissingNode() ? defaultValue : value.asInt();
    }

    private static double doubleValue(JsonNode node, String field, double defaultValue) {
        JsonNode value = node.path(field);
        return value.isMissingNode() ? defaultValue : value.asDouble();
    }

    private static boolean booleanValue(JsonNode node, String field, boolean defaultValue) {
        JsonNode value = node.path(field);
        return value.isMissingNode() ? defaultValue : value.asBoolean();
    }

    private void validate() {
        if (parallelism < 1) {
            throw new IllegalArgumentException("parallelism must be positive");
        }
        if (checkpointInterval.isZero() || checkpointInterval.isNegative()) {
            throw new IllegalArgumentException("checkpoint-interval must be positive");
        }
        if (windowSize.isZero() || windowSize.isNegative()) {
            throw new IllegalArgumentException("window-size must be positive");
        }
        if (windowSlide.isZero() || windowSlide.isNegative()) {
            throw new IllegalArgumentException("window-slide must be positive");
        }
        if (historyCapacity < 1) {
            throw new IllegalArgumentException("history-capacity must be positive");
        }
        if (minHistoryWindows < 1) {
            throw new IllegalArgumentException("min-history-windows must be positive");
        }
        if (minHistoryWindows > historyCapacity) {
            throw new IllegalArgumentException("min-history-windows cannot be greater than history-capacity");
        }
        if (maxRecentEndpoints < 1) {
            throw new IllegalArgumentException("max-recent-endpoints must be positive");
        }
        if (threshold <= 0) {
            throw new IllegalArgumentException("threshold must be positive");
        }
        if (!"latest".equalsIgnoreCase(startingOffsets) && !"earliest".equalsIgnoreCase(startingOffsets)) {
            throw new IllegalArgumentException("starting-offsets must be 'latest' or 'earliest'");
        }
        if (!isSupportedLogLevel(logLevel)) {
            throw new IllegalArgumentException("log-level must be one of trace, debug, info, warn, error");
        }
    }

    public void configureLogging() {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "warn");
        System.setProperty("org.slf4j.simpleLogger.log.com.obsecuritygateway.flink", logLevel);
    }

    private static boolean isSupportedLogLevel(String value) {
        return "trace".equalsIgnoreCase(value)
                || "debug".equalsIgnoreCase(value)
                || "info".equalsIgnoreCase(value)
                || "warn".equalsIgnoreCase(value)
                || "error".equalsIgnoreCase(value);
    }

    public String getBootstrapServers() {
        return bootstrapServers;
    }

    public Duration getCheckpointInterval() {
        return checkpointInterval;
    }

    public int getParallelism() {
        return parallelism;
    }

    public String getInputTopic() {
        return inputTopic;
    }

    public String getOutputTopic() {
        return outputTopic;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getStartingOffsets() {
        return startingOffsets;
    }

    public Duration getWindowSize() {
        return windowSize;
    }

    public Duration getWindowSlide() {
        return windowSlide;
    }

    public Duration getWatermarkOutOfOrderness() {
        return watermarkOutOfOrderness;
    }

    public Duration getStateTtl() {
        return stateTtl;
    }

    public int getHistoryCapacity() {
        return historyCapacity;
    }

    public int getMinHistoryWindows() {
        return minHistoryWindows;
    }

    public int getMaxRecentEndpoints() {
        return maxRecentEndpoints;
    }

    public double getThreshold() {
        return threshold;
    }

    public double getMinAbsoluteIncrease() {
        return minAbsoluteIncrease;
    }

    public boolean isSuccessfulResponsesOnly() {
        return successfulResponsesOnly;
    }

    public String getLogLevel() {
        return logLevel;
    }
}
