package com.obsecuritygateway.decision.service.prompt;

import com.obsecuritygateway.decision.dto.IncidentPromptContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PromptLanguageContractTest {

    @Test
    void instructsLlmToReturnHumanReadableFieldsInRussian() {
        IncidentPromptContext context = new IncidentPromptContext();
        context.setInstruction("Classify the incident.");

        String prompt = new BolaPromptStrategy().buildPrompt(context, """
                {
                  "reasoning_text": "technical explanation in Russian",
                  "reasoning_summary": "short SOC operator friendly summary in Russian",
                  "operator_note": "recommended SOC follow-up in Russian"
                }
                """);

        assertTrue(prompt.contains("Return all human-readable explanation fields in Russian"));
        assertTrue(prompt.contains("reasoning_text"));
        assertTrue(prompt.contains("reasoning_summary"));
        assertTrue(prompt.contains("operator_note"));
    }
}
