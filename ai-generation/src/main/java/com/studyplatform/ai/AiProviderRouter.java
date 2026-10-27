package com.studyplatform.ai;

import com.studyplatform.core.exception.ApiException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chooses which model answers a request, and covers for one that cannot.
 *
 * <p>This is the bean {@code AiService} injects, so every generation in the platform
 * routes through here without any feature knowing a choice was made.
 *
 * <p>Two behaviours matter:
 *
 * <ul>
 *   <li><b>Selection.</b> The configured default is used when it has credentials. An
 *       unconfigured provider is skipped rather than tried and failed, so a deployment
 *       that only has one API key works without further configuration.</li>
 *   <li><b>Failover.</b> If the chosen provider errors, the next configured one is
 *       tried. Rate limits and provider outages are the common case and they are
 *       transient — falling back turns a failed study guide into a slightly slower
 *       one. Failover is opt-out for deployments that would rather fail fast.</li>
 * </ul>
 *
 * <p>Failover does not retry the same provider: the parser downstream already tolerates
 * imperfect output, so a genuine error here means that provider is unavailable, not
 * that it needs another attempt.
 */
@Component
@Primary
@Slf4j
public class AiProviderRouter implements AiProvider {

    private final Map<String, AiProvider> providers = new LinkedHashMap<>();
    private final String preferred;
    private final boolean failoverEnabled;

    public AiProviderRouter(
            List<AiProvider> discovered,
            @Value("${app.ai.provider:claude}") String preferred,
            @Value("${app.ai.failover-enabled:true}") boolean failoverEnabled) {

        this.preferred = preferred;
        this.failoverEnabled = failoverEnabled;

        discovered.stream()
                // Exclude self: this router is itself an AiProvider, and Spring injects
                // every implementation it can find.
                .filter(provider -> !(provider instanceof AiProviderRouter))
                .forEach(provider -> providers.put(provider.name(), provider));
    }

    @PostConstruct
    void reportConfiguration() {
        List<String> configured = providers.values().stream()
                .filter(AiProvider::isConfigured)
                .map(AiProvider::name)
                .toList();

        if (configured.isEmpty()) {
            // Not fatal at startup: the app is still useful without generation, and
            // failing to boot would take every other feature down with it.
            log.warn("No AI provider is configured. Generation will fail until one has "
                    + "an API key. Known providers: {}", providers.keySet());
            return;
        }

        log.info("AI providers configured: {} (preferred: {}, failover: {})",
                configured, preferred, failoverEnabled ? "on" : "off");

        if (!configured.contains(preferred)) {
            log.warn("Preferred AI provider '{}' has no API key; requests will use {}",
                    preferred, configured.get(0));
        }
    }

    @Override
    public String name() {
        return "router";
    }

    @Override
    public boolean isConfigured() {
        return providers.values().stream().anyMatch(AiProvider::isConfigured);
    }

    @Override
    public String complete(String systemPrompt, String userMessage, int maxTokens) {
        List<AiProvider> candidates = order();

        if (candidates.isEmpty()) {
            log.warn("AI generation requested with no provider configured");
            throw new AiUnavailableException(AiUnavailableException.Reason.NOT_CONFIGURED);
        }

        ApiException lastFailure = null;
        ApiException transientFailure = null;

        for (AiProvider provider : candidates) {
            try {
                return provider.complete(systemPrompt, userMessage, maxTokens);
            } catch (ApiException e) {
                lastFailure = e;
                if (e instanceof AiUnavailableException ai && ai.getReason().isTransient()) {
                    transientFailure = e;
                }
                log.warn("Provider '{}' failed: {}", provider.name(), e.getMessage());
                if (!failoverEnabled) {
                    throw e;
                }
            }
        }

        // When every provider failed, the useful thing to report is whether trying
        // again is worth it. One busy provider among exhausted ones means it may be,
        // so that failure is the one shown rather than whichever happened to be last.
        log.error("Every configured AI provider failed");
        if (transientFailure != null) {
            throw transientFailure;
        }
        throw lastFailure != null ? lastFailure
                : new AiUnavailableException(AiUnavailableException.Reason.UNREACHABLE);
    }

    /** The preferred provider first, then the rest — configured ones only. */
    private List<AiProvider> order() {
        AiProvider first = providers.get(preferred);

        return java.util.stream.Stream.concat(
                        first != null ? java.util.stream.Stream.of(first) : java.util.stream.Stream.empty(),
                        providers.values().stream().filter(p -> p != first))
                .filter(AiProvider::isConfigured)
                .toList();
    }
}
