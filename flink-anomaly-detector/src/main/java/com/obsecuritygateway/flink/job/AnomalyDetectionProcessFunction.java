package com.obsecuritygateway.flink.job;

import com.obsecuritygateway.flink.model.SecurityIncidentEvent;
import com.obsecuritygateway.flink.model.TppProfileState;
import com.obsecuritygateway.flink.model.WindowMetricEvent;
import com.obsecuritygateway.flink.service.AnomalyDecisionEngine;
import org.apache.flink.api.common.state.StateTtlConfig;
import org.apache.flink.api.common.state.ValueState;
import org.apache.flink.api.common.state.ValueStateDescriptor;
import org.apache.flink.api.common.time.Time;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;

public class AnomalyDetectionProcessFunction extends KeyedProcessFunction<String, WindowMetricEvent, SecurityIncidentEvent> {

    private static final Logger log = LoggerFactory.getLogger(AnomalyDetectionProcessFunction.class);

    private static final long serialVersionUID = 1L;

    private final int historyCapacity;
    private final int minHistoryWindows;
    private final double threshold;
    private final double minAbsoluteIncrease;
    private final Duration stateTtl;
    private transient ValueState<TppProfileState> profileState;
    private transient AnomalyDecisionEngine decisionEngine;

    public AnomalyDetectionProcessFunction(int historyCapacity, int minHistoryWindows, double threshold,
                                           double minAbsoluteIncrease, Duration stateTtl) {
        this.historyCapacity = historyCapacity;
        this.minHistoryWindows = minHistoryWindows;
        this.threshold = threshold;
        this.minAbsoluteIncrease = minAbsoluteIncrease;
        this.stateTtl = stateTtl;
    }

    @Override
    public void open(Configuration parameters) {
        ValueStateDescriptor<TppProfileState> descriptor = new ValueStateDescriptor<>("tpp-profile", TppProfileState.class);
        StateTtlConfig ttlConfig = StateTtlConfig
                .newBuilder(Time.milliseconds(stateTtl.toMillis()))
                .setUpdateType(StateTtlConfig.UpdateType.OnCreateAndWrite)
                .setStateVisibility(StateTtlConfig.StateVisibility.NeverReturnExpired)
                .build();
        descriptor.enableTimeToLive(ttlConfig);
        profileState = getRuntimeContext().getState(descriptor);
        decisionEngine = new AnomalyDecisionEngine(historyCapacity, minHistoryWindows, threshold, minAbsoluteIncrease);
    }

    @Override
    public void processElement(WindowMetricEvent metric, Context context, Collector<SecurityIncidentEvent> out) throws Exception {
        TppProfileState profile = profileState.value();
        if (profile == null) {
            profile = new TppProfileState(metric.getTppId());
            log.debug("Created cold-start profile for tpp_id={}", metric.getTppId());
        }

        Optional<SecurityIncidentEvent> incident = decisionEngine.evaluate(profile, metric);
        profileState.update(profile);
        incident.ifPresent(securityIncident -> {
            log.info(
                    "Security incident detected: incident_id={}, tpp_id={}, metric={}, current_value={}, baseline_median={}, baseline_mad={}, robust_z_score={}, threshold={}, window_start={}, window_end={}",
                    securityIncident.getIncidentId(),
                    securityIncident.getTppId(),
                    securityIncident.getTrippedMetric(),
                    securityIncident.getCurrentWindowValue(),
                    securityIncident.getBaselineMedian(),
                    securityIncident.getBaselineMad(),
                    securityIncident.getCalculatedRobustZScore(),
                    securityIncident.getThreshold(),
                    securityIncident.getWindowStart(),
                    securityIncident.getWindowEnd()
            );
            out.collect(securityIncident);
        });
        if (incident.isEmpty()) {
            log.debug(
                    "Window accepted as baseline/normal: tpp_id={}, metric={}, value={}, history_windows={}",
                    metric.getTppId(),
                    metric.getMetricName(),
                    metric.getMetricValue(),
                    profile.historySize()
            );
        }
    }
}
