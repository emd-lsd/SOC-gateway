package com.obsecuritygateway.flink.model;

import java.io.Serializable;
public class EnrichedApiLogEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private String eventId;
    private long timestampEpochMillis;
    private String tppId;
    private String httpMethod;
    private String endpoint;
    private int responseStatus;
    private String accountId;

    public EnrichedApiLogEvent() {
    }

    public EnrichedApiLogEvent(RawApiLogEvent rawEvent, String accountId) {
        this.eventId = rawEvent.getEventId();
        this.timestampEpochMillis = rawEvent.getTimestamp().toEpochMilli();
        this.tppId = rawEvent.getTppId();
        this.httpMethod = rawEvent.getHttpMethod();
        this.endpoint = rawEvent.getEndpoint();
        this.responseStatus = rawEvent.getResponseStatus();
        this.accountId = accountId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public long getTimestampEpochMillis() {
        return timestampEpochMillis;
    }

    public void setTimestampEpochMillis(long timestampEpochMillis) {
        this.timestampEpochMillis = timestampEpochMillis;
    }

    public String getTppId() {
        return tppId;
    }

    public void setTppId(String tppId) {
        this.tppId = tppId;
    }

    public String getHttpMethod() {
        return httpMethod;
    }

    public void setHttpMethod(String httpMethod) {
        this.httpMethod = httpMethod;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public int getResponseStatus() {
        return responseStatus;
    }

    public void setResponseStatus(int responseStatus) {
        this.responseStatus = responseStatus;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }
}
