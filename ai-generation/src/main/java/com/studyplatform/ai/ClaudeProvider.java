package com.studyplatform.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Claude, via {@link ClaudeClient}.
 *
 * <p>A thin adapter rather than a merge: {@code ClaudeClient} owns the wire format and
 * this owns the platform's contract, so the vendor's request shape can change without
 * touching anything that routes between providers.
 */
@Component
@RequiredArgsConstructor
public class ClaudeProvider implements AiProvider {

    private final ClaudeClient claudeClient;

    @Value("${app.claude.api-key:}")
    private String apiKey;

    @Override
    public String name() {
        return "claude";
    }

    @Override
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Override
    public String complete(String systemPrompt, String userMessage, int maxTokens) {
        return claudeClient.chat(systemPrompt, userMessage, maxTokens);
    }
}
