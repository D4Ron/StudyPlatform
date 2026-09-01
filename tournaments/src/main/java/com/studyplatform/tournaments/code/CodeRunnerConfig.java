package com.studyplatform.tournaments.code;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * Decides whether entrants' code actually runs.
 *
 * <p>Off unless a deployment explicitly turns it on. Executing submitted code is the
 * highest-risk capability in the platform, so the safe state is the default and
 * enabling it is a deliberate act rather than something that happens because a
 * dependency was added.
 */
@Configuration
@Slf4j
public class CodeRunnerConfig {

    @Bean
    @ConditionalOnProperty(name = "app.code-runner.enabled", havingValue = "true")
    public CodeRunner pistonCodeRunner(
            @Value("${app.code-runner.url:https://emkc.org}") String url,
            @Value("${app.code-runner.run-timeout-ms:3000}") int runTimeoutMillis,
            @Value("${app.code-runner.max-test-cases:20}") int maxTestCases) {

        log.warn("Code execution is ENABLED via {} — entrants' submitted code will run. "
                + "Use a self-hosted runner for anything beyond light use.", url);

        return new PistonCodeRunner(url, runTimeoutMillis, maxTestCases, Duration.ofSeconds(30));
    }

    /**
     * The default. Accepts code-challenge answers and leaves them for review rather
     * than running them, so the feature degrades to manual grading instead of
     * disappearing or, worse, silently marking everything correct.
     */
    @Bean
    @ConditionalOnMissingBean(CodeRunner.class)
    public CodeRunner disabledCodeRunner() {
        log.info("Code execution is disabled. Code-challenge answers will be recorded "
                + "for manual review. Set app.code-runner.enabled=true to run them.");

        return new CodeRunner() {
            @Override
            public boolean isEnabled() {
                return false;
            }

            @Override
            public Result run(String language, String source, List<TestCase> testCases) {
                return Result.errored("Automatic code execution is not enabled.");
            }
        };
    }
}
