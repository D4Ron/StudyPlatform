package com.studyplatform.support;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Skips integration tests when no Docker daemon is reachable.
 *
 * <p>Implemented as an {@link ExecutionCondition} registered with {@code @ExtendWith}
 * rather than JUnit's {@code @EnabledIf}: {@code @EnabledIf} is not {@code @Inherited},
 * so declaring it on an abstract base class has no effect on the subclasses that
 * actually run — whereas {@code @ExtendWith} is inherited and reliably applies to every
 * subclass.
 *
 * <p>Conditions are evaluated before any {@code BeforeAllCallback}, so this runs ahead
 * of {@code SpringExtension} and prevents Spring from resolving the
 * {@code @ServiceConnection} container field, which itself needs Docker to resolve the
 * image name.
 */
public class DockerAvailableCondition implements ExecutionCondition {

    private static final ConditionEvaluationResult ENABLED =
            ConditionEvaluationResult.enabled("Docker is available");

    private static final ConditionEvaluationResult DISABLED =
            ConditionEvaluationResult.disabled(
                    "SKIPPED: no Docker daemon reachable",
                    "These tests need PostgreSQL via Testcontainers. Start Docker Desktop "
                            + "and re-run. CI checks for the daemon separately, so this "
                            + "can never be skipped there.");

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        return DockerAvailable.isAvailable() ? ENABLED : DISABLED;
    }
}
