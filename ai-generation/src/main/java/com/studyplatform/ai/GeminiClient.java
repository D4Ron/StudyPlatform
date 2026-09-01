package com.studyplatform.ai;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.studyplatform.core.exception.ApiException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * Google Gemini over its REST API.
 *
 * <p>Gemini's request shape differs from Claude's in ways that matter here: the system
 * instruction is a separate top-level object rather than a string field, content is
 * nested two levels deep in {@code contents[].parts[].text}, and the API key travels as
 * a query parameter rather than a header. None of that leaks past {@link GeminiProvider}.
 *
 * <p>Its output differs too — Gemini is markedly more inclined to wrap JSON in markdown
 * fences and add a sentence of preamble. That is exactly why every provider's response
 * goes through the four-level parser in {@code AiService} rather than being trusted.
 */
@Component
@Slf4j
public class GeminiClient {

    private static final String API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s";

    private final RestTemplate restTemplate = new RestTemplate();
    private final String apiKey;
    private final String model;

    public GeminiClient(
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-2.0-flash}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String chat(String systemPrompt, String userMessage, int maxTokens) {
        if (!isConfigured()) {
            throw ApiException.badRequest(
                    "Gemini is not configured. Set app.gemini.api-key to use it.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        GeminiRequest request = new GeminiRequest();
        request.setSystemInstruction(new Content(List.of(new Part(systemPrompt))));
        request.setContents(List.of(new Content(List.of(new Part(userMessage)))));
        request.setGenerationConfig(new GenerationConfig(maxTokens));

        try {
            log.info("Calling Gemini — model: {}, tokens: {}, prompt length: {} chars",
                    model, maxTokens, userMessage.length());

            ResponseEntity<GeminiResponse> response = restTemplate.exchange(
                    String.format(API_URL, model, apiKey),
                    HttpMethod.POST,
                    new HttpEntity<>(request, headers),
                    GeminiResponse.class);

            GeminiResponse body = response.getBody();
            if (body == null || body.getCandidates() == null || body.getCandidates().isEmpty()) {
                throw ApiException.badRequest("Empty response from Gemini");
            }

            Content content = body.getCandidates().get(0).getContent();
            if (content == null || content.getParts() == null || content.getParts().isEmpty()) {
                // A candidate with no parts usually means the safety filter blocked it.
                throw ApiException.badRequest("Gemini returned no usable content");
            }

            String text = content.getParts().get(0).getText();
            log.info("Gemini response received — {} chars", text == null ? 0 : text.length());
            return text;

        } catch (RestClientException e) {
            // The URL carries the API key, so it must never reach a log or a client.
            log.error("Gemini call failed: {}", e.getMessage());
            throw ApiException.badRequest("AI service unavailable. Please try again later.");
        }
    }

    // ── Request/response shapes ───────────────────────────────

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    static class GeminiRequest {
        @JsonProperty("system_instruction")
        private Content systemInstruction;
        private List<Content> contents;
        private GenerationConfig generationConfig;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Content {
        private List<Part> parts;

        Content() {
        }

        Content(List<Part> parts) {
            this.parts = parts;
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Part {
        private String text;

        Part() {
        }

        Part(String text) {
            this.text = text;
        }
    }

    @Data
    static class GenerationConfig {
        private int maxOutputTokens;

        GenerationConfig() {
        }

        GenerationConfig(int maxOutputTokens) {
            this.maxOutputTokens = maxOutputTokens;
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class GeminiResponse {
        private List<Candidate> candidates;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Candidate {
        private Content content;
        private String finishReason;
    }
}
