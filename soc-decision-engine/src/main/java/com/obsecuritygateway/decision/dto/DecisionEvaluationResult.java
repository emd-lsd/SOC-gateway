package com.obsecuritygateway.decision.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class DecisionEvaluationResult {

    private final AiVerdictResponse verdict;
    private final String provider;
    private final String model;
    private final String rawPrompt;
    private final JsonNode rawResponse;

    public DecisionEvaluationResult(AiVerdictResponse verdict, String provider, String model, String rawPrompt, JsonNode rawResponse) {
        this.verdict = verdict;
        this.provider = provider;
        this.model = model;
        this.rawPrompt = rawPrompt;
        this.rawResponse = rawResponse;
    }

    public AiVerdictResponse getVerdict() {
        return verdict;
    }

    public String getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    public String getRawPrompt() {
        return rawPrompt;
    }

    public JsonNode getRawResponse() {
        return rawResponse;
    }
}
