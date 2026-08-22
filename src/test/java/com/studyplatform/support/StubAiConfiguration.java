package com.studyplatform.support;

import com.studyplatform.ai.ClaudeClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Replaces the real {@link ClaudeClient} in tests so no test ever calls a live LLM
 * (which would be slow, billed, and non-deterministic).
 *
 * <p>By default {@link StubClaudeClient} returns a small well-formed JSON object.
 * A test that needs a specific response — including a deliberately malformed one, to
 * exercise the four-level parser in {@code AiService} — enqueues it first:
 *
 * <pre>{@code
 * @Autowired StubAiConfiguration.StubClaudeClient ai;
 *
 * ai.enqueue("{\"title\": \"Truncated\", \"sections\": [");  // repaired at level 2
 * }</pre>
 *
 * <p>When Phase 3 introduces the {@code AiProvider} interface, this stub moves behind
 * it and stops depending on a vendor-specific client.
 */
@TestConfiguration
public class StubAiConfiguration {

    @Bean
    @Primary
    public StubClaudeClient stubClaudeClient() {
        return new StubClaudeClient();
    }

    @Slf4j
    public static class StubClaudeClient extends ClaudeClient {

        /** Well-formed default so the happy path needs no setup. */
        public static final String DEFAULT_RESPONSE = """
                {"title":"Stub response","sections":[],"totalEstimatedMinutes":0}""";

        private final Deque<String> queued = new ArrayDeque<>();

        public StubClaudeClient() {
            super("stub-api-key", "stub-model", 1024);
        }

        /** Queue the next response. Calls beyond the queue get {@link #DEFAULT_RESPONSE}. */
        public void enqueue(String response) {
            queued.addLast(response);
        }

        public void reset() {
            queued.clear();
        }

        @Override
        public String chat(String systemPrompt, String userMessage) {
            return chat(systemPrompt, userMessage, 0);
        }

        @Override
        public String chat(String systemPrompt, String userMessage, int tokens) {
            String response = queued.isEmpty() ? DEFAULT_RESPONSE : queued.removeFirst();
            log.debug("StubClaudeClient returning {} chars", response.length());
            return response;
        }
    }
}
