package com.obsecuritygateway.flink.job;

import com.obsecuritygateway.flink.model.EnrichedApiLogEvent;
import com.obsecuritygateway.flink.model.WindowMetricEvent;
import org.apache.flink.streaming.api.functions.windowing.ProcessWindowFunction;
import org.apache.flink.streaming.api.windowing.windows.TimeWindow;
import org.apache.flink.util.Collector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class UniqueAccountsWindowFunction extends ProcessWindowFunction<EnrichedApiLogEvent, WindowMetricEvent, String, TimeWindow> {

    private static final long serialVersionUID = 1L;

    private final int maxRecentEndpoints;

    public UniqueAccountsWindowFunction(int maxRecentEndpoints) {
        this.maxRecentEndpoints = maxRecentEndpoints;
    }

    @Override
    public void process(String tppId, Context context, Iterable<EnrichedApiLogEvent> elements, Collector<WindowMetricEvent> out) {
        Set<String> uniqueAccounts = new HashSet<>();
        List<String> recentEndpoints = new ArrayList<>();
        long eventsCount = 0;

        for (EnrichedApiLogEvent element : elements) {
            uniqueAccounts.add(element.getAccountId());
            if (recentEndpoints.size() < maxRecentEndpoints) {
                recentEndpoints.add(element.getEndpoint());
            }
            eventsCount++;
        }

        out.collect(new WindowMetricEvent(
                tppId,
                context.window().getStart(),
                context.window().getEnd(),
                WindowMetricEvent.UNIQUE_ACCOUNT_IDS_COUNT,
                uniqueAccounts.size(),
                recentEndpoints.toArray(new String[0]),
                eventsCount
        ));
    }
}
