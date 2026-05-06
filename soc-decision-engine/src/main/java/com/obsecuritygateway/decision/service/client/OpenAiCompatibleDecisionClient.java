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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class OpenAiCompatibleDecisionClient implements DecisionClientPort {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleDecisionClient.class);

    private final SocDecisionProperties properties;
    private final ObjectMapper objectMapper;
    private final OpenAIClient client;

    public OpenAiCompatibleDecisionClient(SocDecisionProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        OpenAIOkHttpClient.Builder builder = OpenAIOkHttpClient.builder()
                .apiKey(resolveApiKey(properties))
                .baseUrl(properties.getLlm().getBaseUrl())
                .timeout(properties.getLlm().getTimeout())
                .maxRetries(1);
        putOptionalHeader(builder, "HTTP-Referer", properties.getLlm().getReferer());
        putOptionalHeader(builder, "X-OpenRouter-Title", properties.getLlm().getTitle());
        this.client = builder.build();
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
                .maxCompletionTokens(properties.getLlm().getMaxCompletionTokens())
                .build();

        log.info(
                "Calling OpenAI-compatible provider: incident_id={}, tpp_id={}, provider={}, model={}, base_url={}",
                context.getIncidentId(),
                context.getTppId(),
                properties.getLlm().getProvider(),
                properties.getLlm().getModel(),
                properties.getLlm().getBaseUrl()
        );
        ChatCompletion completion = client.chat().completions().create(params);
        String content = completion.choices().stream()
                .findFirst()
                .flatMap(choice -> choice.message().content())
                .orElseThrow(() -> new IllegalStateException("LLM provider returned empty response"));
        log.debug(
                "OpenAI-compatible provider returned content: incident_id={}, tpp_id={}, content_chars={}",
                context.getIncidentId(),
                context.getTppId(),
                content.length()
        );

        try {
            return objectMapper.readValue(extractJson(content), AiVerdictResponse.class);
        } catch (Exception ex) {
            throw new IllegalStateException("LLM provider returned invalid structured output", ex);
        }
    }

    private static void putOptionalHeader(OpenAIOkHttpClient.Builder builder, String name, String value) {
        if (value != null && !value.isBlank()) {
            builder.putHeader(name, value);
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
