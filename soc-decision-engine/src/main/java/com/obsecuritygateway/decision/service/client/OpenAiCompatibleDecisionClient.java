package com.obsecuritygateway.decision.service.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.obsecuritygateway.decision.config.SocDecisionProperties;
import com.obsecuritygateway.decision.dto.AiVerdictResponse;
import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import org.springframework.stereotype.Component;

@Component
public class OpenAiCompatibleDecisionClient implements DecisionClientPort {

    private final SocDecisionProperties properties;
    private final ObjectMapper objectMapper;
    private final OpenAIClient client;

    public OpenAiCompatibleDecisionClient(SocDecisionProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.client = OpenAIOkHttpClient.builder()
                .apiKey(resolveApiKey(properties))
                .baseUrl(properties.getLlm().getBaseUrl())
                .build();
    }

    @Override
    public AiVerdictResponse analyze(IncidentPromptContext context, String prompt) {
        if (properties.getLlm().getApiKey() == null || properties.getLlm().getApiKey().isBlank()) {
            throw new IllegalStateException("SOC_LLM_API_KEY is required for llm mode");
        }

        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(properties.getLlm().getModel())
                .addUserMessage(prompt)
                .temperature(properties.getLlm().getTemperature())
                .build();

        ChatCompletion completion = client.chat().completions().create(params);
        String content = completion.choices().stream()
                .findFirst()
                .flatMap(choice -> choice.message().content())
                .orElseThrow(() -> new IllegalStateException("LLM provider returned empty response"));

        try {
            return objectMapper.readValue(extractJson(content), AiVerdictResponse.class);
        } catch (Exception ex) {
            throw new IllegalStateException("LLM provider returned invalid structured output", ex);
        }
    }

    private static String resolveApiKey(SocDecisionProperties properties) {
        String apiKey = properties.getLlm().getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return "not-configured";
        }
        return apiKey;
    }

    private String extractJson(String content) {
        try {
            JsonNode json = objectMapper.readTree(content);
            return objectMapper.writeValueAsString(json);
        } catch (Exception ignored) {
            int start = content.indexOf('{');
            int end = content.lastIndexOf('}');
            if (start >= 0 && end > start) {
                return content.substring(start, end + 1);
            }
            return content;
        }
    }
}
