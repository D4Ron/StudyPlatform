package com.studyplatform.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Gemini, via {@link GeminiClient}. */
@Component
@RequiredArgsConstructor
public class GeminiProvider implements AiProvider {

    private final GeminiClient geminiClient;

    @Override
    public String name() {
        return "gemini";
    }

    @Override
    public boolean isConfigured() {
        return geminiClient.isConfigured();
    }

    @Override
    public String complete(String systemPrompt, String userMessage, int maxTokens) {
        return geminiClient.chat(systemPrompt, userMessage, maxTokens);
    }
}
