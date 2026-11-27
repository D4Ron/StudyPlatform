package com.studyplatform.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Component
@Slf4j
public class ClaudeClient {

    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String API_VERSION = "2023-06-01";

    private final RestTemplate restTemplate;
    private final String apiKey;
    private final String model;
    private final int maxTokens;

    public ClaudeClient(
            @Value("${app.claude.api-key}") String apiKey,
            @Value("${app.claude.model}") String model,
            @Value("${app.claude.max-tokens}") int maxTokens) {
        this.restTemplate = new RestTemplate();
        this.apiKey = apiKey;
        this.model = model;
        this.maxTokens = maxTokens;
    }

    /**
     * Send a message to Claude and get the text response.
     *
     * @param systemPrompt The system instruction (role, constraints, format)
     * @param userMessage  The user's input
     * @return Claude's text response
     */
    public String chat(String systemPrompt, String userMessage) {
        return chat(systemPrompt, userMessage, maxTokens);
    }

    /**
     * Send a message with custom max tokens.
     */
    public String chat(String systemPrompt, String userMessage, int tokens) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Claude called without app.claude.api-key set");
            throw new AiUnavailableException(AiUnavailableException.Reason.NOT_CONFIGURED);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-api-key", apiKey);
        headers.set("anthropic-version", API_VERSION);

        ClaudeRequest request = new ClaudeRequest();
        request.setModel(model);
        request.setMaxTokens(tokens);
        request.setSystem(systemPrompt);
        request.setMessages(List.of(new Message("user", userMessage)));

        HttpEntity<ClaudeRequest> entity = new HttpEntity<>(request, headers);

        try {
            log.info("Calling Claude API — model: {}, tokens: {}, prompt length: {} chars",
                    model, tokens, userMessage.length());

            ResponseEntity<ClaudeResponse> response = restTemplate.exchange(
                    API_URL, HttpMethod.POST, entity, ClaudeResponse.class);

            if (response.getBody() == null || response.getBody().getContent() == null
                    || response.getBody().getContent().isEmpty()) {
                log.warn("Claude returned an empty response");
                throw new AiUnavailableException(AiUnavailableException.Reason.BUSY);
            }

            String text = textOf(response.getBody());
            if (text.isBlank()) {
                // Newer models can answer with only non-text blocks (thinking), or stop
                // before writing anything; neither is a usable answer.
                log.warn("Claude returned no text (stop_reason: {})", response.getBody().getStopReason());
                throw new AiUnavailableException(AiUnavailableException.Reason.BUSY);
            }
            log.info("Claude response received — {} chars", text.length());
            return text;

        } catch (HttpStatusCodeException e) {
            // The provider answered. What it said decides whether retrying can help.
            var reason = AiUnavailableException.classify(e.getStatusCode(), e.getResponseBodyAsString());
            log.error("Claude API call failed ({}): {} {}", reason, e.getStatusCode(),
                    e.getResponseBodyAsString());
            throw new AiUnavailableException(reason);

        } catch (RestClientException e) {
            // No answer at all: DNS, refused connection, timeout. That is this server's
            // link to the provider, not the student's — which is why nothing here may
            // tell them to check their own connection.
            log.error("Claude API unreachable: {}", e.getMessage());
            throw new AiUnavailableException(AiUnavailableException.Reason.UNREACHABLE);
        }
    }

    /**
     * The answer's text: every {@code text} block, in order.
     *
     * <p>Reading only the first block broke on current models, which may open the reply
     * with a thinking block that carries no text, so the answer came back null.
     */
    static String textOf(ClaudeResponse response) {
        StringBuilder text = new StringBuilder();
        for (ContentBlock block : response.getContent()) {
            if ("text".equals(block.getType()) && block.getText() != null) {
                text.append(block.getText());
            }
        }
        return text.toString();
    }

    // ── Request/Response DTOs ─────────────────────────────────

    @Data
    static class ClaudeRequest {
        private String model;
        @JsonProperty("max_tokens")
        private int maxTokens;
        private String system;
        private List<Message> messages;
    }

    @Data
    static class Message {
        private final String role;
        private final String content;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ClaudeResponse {
        private String id;
        private String model;
        private String role;
        private List<ContentBlock> content;
        @JsonProperty("stop_reason")
        private String stopReason;
        private Usage usage;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ContentBlock {
        private String type;
        private String text;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Usage {
        @JsonProperty("input_tokens")
        private int inputTokens;
        @JsonProperty("output_tokens")
        private int outputTokens;
    }
}
