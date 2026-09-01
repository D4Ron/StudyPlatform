package com.studyplatform.ai;

/**
 * One large language model the platform can generate with.
 *
 * <p>Deliberately narrow: a system prompt, a user message, a token ceiling, and text
 * back. Everything above this — prompt construction, the four-level defensive JSON
 * parsing, retries — is provider-agnostic and lives in {@link AiService}, so adding a
 * provider means implementing three methods and nothing else.
 *
 * <p>Implementations return raw text and do not attempt to parse or validate it. That
 * is the point: every provider's output goes through the same parser, which is what
 * keeps clients safe from the differences between them.
 */
public interface AiProvider {

    /** Short identifier used in configuration and logs, e.g. {@code claude}. */
    String name();

    /**
     * Whether this provider has the credentials it needs.
     *
     * <p>Checked rather than assumed, so an unconfigured provider is skipped during
     * routing instead of failing every request it is handed.
     */
    boolean isConfigured();

    /**
     * Sends a single completion request.
     *
     * @param systemPrompt instruction defining role, constraints and output format
     * @param userMessage  the actual request
     * @param maxTokens    ceiling on the response
     * @return the model's raw text response
     * @throws com.studyplatform.core.exception.ApiException with a user-safe message if
     *                                                       the call fails
     */
    String complete(String systemPrompt, String userMessage, int maxTokens);
}
