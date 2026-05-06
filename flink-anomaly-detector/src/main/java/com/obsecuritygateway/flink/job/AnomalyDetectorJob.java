package com.obsecuritygateway.flink.job;

import com.obsecuritygateway.flink.config.AnomalyDetectorConfig;
import com.obsecuritygateway.flink.model.EnrichedApiLogEvent;
import com.obsecuritygateway.flink.model.RawApiLogEvent;
import com.obsecuritygateway.flink.model.SecurityIncidentEvent;
import com.obsecuritygateway.flink.serde.JsonDeserializationSchema;
import com.obsecuritygateway.flink.serde.JsonSerializationSchema;
import com.obsecuritygateway.flink.util.RawApiLogEventEnricher;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.connector.base.DeliveryGuarantee;
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema;
import org.apache.flink.connector.kafka.sink.KafkaSink;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.windowing.assigners.SlidingEventTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AnomalyDetectorJob {

    public static void main(String[] args) throws Exception {
        AnomalyDetectorConfig config = AnomalyDetectorConfig.fromArgs(args);
        config.configureLogging();
        Logger log = LoggerFactory.getLogger(AnomalyDetectorJob.class);
        log.info(
                "Starting Flink anomaly detector: inputTopic={}, outputTopic={}, groupId={}, windowSize={}, windowSlide={}, threshold={}, minHistoryWindows={}, logLevel={}",
                config.getInputTopic(),
                config.getOutputTopic(),
                config.getGroupId(),
                config.getWindowSize(),
                config.getWindowSlide(),
                config.getThreshold(),
                config.getMinHistoryWindows(),
                config.getLogLevel()
        );

        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.setParallelism(config.getParallelism());
        env.enableCheckpointing(config.getCheckpointInterval().toMillis());

        KafkaSource<RawApiLogEvent> source = KafkaSource.<RawApiLogEvent>builder()
                .setBootstrapServers(config.getBootstrapServers())
                .setTopics(config.getInputTopic())
                .setGroupId(config.getGroupId())
                .setStartingOffsets(startingOffsets(config.getStartingOffsets()))
                .setValueOnlyDeserializer(new JsonDeserializationSchema<>(RawApiLogEvent.class))
                .build();

        KafkaSink<SecurityIncidentEvent> sink = KafkaSink.<SecurityIncidentEvent>builder()
                .setBootstrapServers(config.getBootstrapServers())
                .setRecordSerializer(KafkaRecordSerializationSchema.builder()
                        .setTopic(config.getOutputTopic())
                        .setValueSerializationSchema(new JsonSerializationSchema<SecurityIncidentEvent>())
                        .build())
                .setDeliveryGuarantee(DeliveryGuarantee.NONE)
                .build();

        RawApiLogEventEnricher enricher = new RawApiLogEventEnricher(config.isSuccessfulResponsesOnly());

        DataStream<EnrichedApiLogEvent> enrichedEvents = env
                .fromSource(source, WatermarkStrategy.noWatermarks(), "raw-api-logs-source")
                .flatMap((RawApiLogEvent rawEvent, org.apache.flink.util.Collector<EnrichedApiLogEvent> out) ->
                        enricher.enrich(rawEvent).ifPresent(out::collect))
                .returns(EnrichedApiLogEvent.class)
                .assignTimestampsAndWatermarks(WatermarkStrategy
                        .<EnrichedApiLogEvent>forBoundedOutOfOrderness(config.getWatermarkOutOfOrderness())
                        .withTimestampAssigner((event, recordTimestamp) -> event.getTimestampEpochMillis()));

        enrichedEvents
                .keyBy(EnrichedApiLogEvent::getTppId)
                .window(SlidingEventTimeWindows.of(
                        Time.milliseconds(config.getWindowSize().toMillis()),
                        Time.milliseconds(config.getWindowSlide().toMillis())))
                .process(new UniqueAccountsWindowFunction(config.getMaxRecentEndpoints()))
                .keyBy(metric -> metric.getTppId())
                .process(new AnomalyDetectionProcessFunction(
                        config.getHistoryCapacity(),
                        config.getMinHistoryWindows(),
                        config.getThreshold(),
                        config.getMinAbsoluteIncrease(),
                        config.getStateTtl()))
                .sinkTo(sink)
                .name("security-incidents-sink");

        env.execute("Open Banking Robust Z-Score Anomaly Detector");
    }

    private static OffsetsInitializer startingOffsets(String value) {
        if ("earliest".equalsIgnoreCase(value)) {
            return OffsetsInitializer.earliest();
        }
        return OffsetsInitializer.latest();
    }
}
