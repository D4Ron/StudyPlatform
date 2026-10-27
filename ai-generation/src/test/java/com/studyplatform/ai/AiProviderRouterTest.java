package com.studyplatform.ai;

import com.studyplatform.core.exception.ApiException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Routing and failover, tested without Spring or a network — the router is plain
 * enough to construct directly, so these run in milliseconds and need no Docker.
 */
class AiProviderRouterTest {

    /** A provider that records its calls and can be told to fail. */
    private static final class FakeProvider implements AiProvider {
        private final String name;
        private final boolean configured;
        private final boolean fails;
        final AtomicInteger calls = new AtomicInteger();

        FakeProvider(String name, boolean configured, boolean fails) {
            this.name = name;
            this.configured = configured;
            this.fails = fails;
        }

        @Override public String name() { return name; }
        @Override public boolean isConfigured() { return configured; }

        @Override
        public String complete(String systemPrompt, String userMessage, int maxTokens) {
            calls.incrementAndGet();
            if (fails) {
                throw ApiException.badRequest(name + " is unavailable");
            }
            return "answer from " + name;
        }
    }

    private AiProviderRouter router(String preferred, boolean failover, AiProvider... providers) {
        return new AiProviderRouter(List.of(providers), preferred, failover);
    }

    @Test
    @DisplayName("the preferred provider answers when it is configured")
    void preferredProviderWins() {
        FakeProvider claude = new FakeProvider("claude", true, false);
        FakeProvider gemini = new FakeProvider("gemini", true, false);

        String answer = router("gemini", true, claude, gemini)
                .complete("system", "user", 100);

        assertThat(answer).isEqualTo("answer from gemini");
        assertThat(claude.calls).hasValue(0);
    }

    @Test
    @DisplayName("an unconfigured provider is skipped, not tried and failed")
    void unconfiguredPreferredIsSkipped() {
        FakeProvider claude = new FakeProvider("claude", false, false);
        FakeProvider gemini = new FakeProvider("gemini", true, false);

        String answer = router("claude", true, claude, gemini)
                .complete("system", "user", 100);

        assertThat(answer)
                .as("a deployment with only one API key should work with no extra config")
                .isEqualTo("answer from gemini");
        assertThat(claude.calls).hasValue(0);
    }

    @Test
    @DisplayName("a failing provider falls back to the next one")
    void failoverToTheNextProvider() {
        FakeProvider claude = new FakeProvider("claude", true, true);
        FakeProvider gemini = new FakeProvider("gemini", true, false);

        String answer = router("claude", true, claude, gemini)
                .complete("system", "user", 100);

        assertThat(answer)
                .as("a rate limit should slow a generation down, not fail it")
                .isEqualTo("answer from gemini");
        assertThat(claude.calls).hasValue(1);
        assertThat(gemini.calls).hasValue(1);
    }

    @Test
    @DisplayName("failover can be switched off to fail fast")
    void failoverCanBeDisabled() {
        FakeProvider claude = new FakeProvider("claude", true, true);
        FakeProvider gemini = new FakeProvider("gemini", true, false);

        assertThatThrownBy(() -> router("claude", false, claude, gemini)
                .complete("system", "user", 100))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("claude is unavailable");

        assertThat(gemini.calls)
                .as("with failover off the second provider must not be consulted")
                .hasValue(0);
    }

    @Test
    @DisplayName("the last failure is surfaced when every provider fails")
    void everyProviderFailing() {
        FakeProvider claude = new FakeProvider("claude", true, true);
        FakeProvider gemini = new FakeProvider("gemini", true, true);

        assertThatThrownBy(() -> router("claude", true, claude, gemini)
                .complete("system", "user", 100))
                .isInstanceOf(ApiException.class);

        assertThat(claude.calls).hasValue(1);
        assertThat(gemini.calls).hasValue(1);
    }

    @Test
    @DisplayName("no configured provider gives a clear message, not a null pointer")
    void nothingConfigured() {
        FakeProvider claude = new FakeProvider("claude", false, false);

        AiProviderRouter router = router("claude", true, claude);

        assertThat(router.isConfigured()).isFalse();
        assertThatThrownBy(() -> router.complete("system", "user", 100))
                .isInstanceOfSatisfying(AiUnavailableException.class, e ->
                        assertThat(e.getReason())
                                .as("permanent until an administrator acts, so not worth retrying")
                                .isEqualTo(AiUnavailableException.Reason.NOT_CONFIGURED));
    }

    @Test
    @DisplayName("when every provider fails, a transient failure is the one reported")
    void transientFailureWinsOverPermanentOne() {
        AiProvider busyFirst = new AiProvider() {
            public String name() { return "claude"; }
            public boolean isConfigured() { return true; }
            public String complete(String s, String u, int t) {
                throw new AiUnavailableException(AiUnavailableException.Reason.BUSY);
            }
        };
        AiProvider exhaustedLast = new AiProvider() {
            public String name() { return "gemini"; }
            public boolean isConfigured() { return true; }
            public String complete(String s, String u, int t) {
                throw new AiUnavailableException(AiUnavailableException.Reason.QUOTA_EXHAUSTED);
            }
        };

        AiProviderRouter router = router("claude", true, busyFirst, exhaustedLast);

        // The busy provider failed first and the exhausted one last. Reporting the last
        // would tell students not to retry, when one of the two may well answer shortly.
        assertThatThrownBy(() -> router.complete("system", "user", 100))
                .isInstanceOfSatisfying(AiUnavailableException.class, e ->
                        assertThat(e.getReason()).isEqualTo(AiUnavailableException.Reason.BUSY));
    }

    @Test
    @DisplayName("an unknown preferred name still routes rather than failing")
    void unknownPreferredFallsBackToWhatExists() {
        FakeProvider claude = new FakeProvider("claude", true, false);

        String answer = router("typo", true, claude).complete("system", "user", 100);

        assertThat(answer)
                .as("a misconfigured provider name must not take generation down")
                .isEqualTo("answer from claude");
    }
}
