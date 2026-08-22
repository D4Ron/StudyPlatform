package com.studyplatform.support;

import org.testcontainers.DockerClientFactory;

/**
 * Whether a usable Docker daemon is reachable.
 *
 * <p>Integration tests run against a real PostgreSQL container. Without Docker they
 * cannot run at all, and the useful behaviour is to skip them with a clear reason
 * rather than fail the build with a stack trace — otherwise a developer without Docker
 * cannot run the unit tests either.
 *
 * <p>CI verifies the daemon is present in its own step, so a skip there is impossible:
 * the pipeline fails before the tests if Docker is missing. A skip therefore only ever
 * means "this machine has no Docker", never "these tests were quietly dropped".
 */
public final class DockerAvailable {

    private DockerAvailable() {
    }

    /** Referenced by {@code @EnabledIf} on {@link AbstractIntegrationTest}. */
    public static boolean isAvailable() {
        try {
            // Returns false rather than throwing when no daemon is reachable.
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable t) {
            return false;
        }
    }
}
