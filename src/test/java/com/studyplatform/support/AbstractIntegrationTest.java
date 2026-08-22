package com.studyplatform.support;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base class for integration tests.
 *
 * <p>Boots the full application against a real PostgreSQL container rather than an
 * in-memory database, so Flyway migrations, {@code jsonb} columns, and UUID handling
 * are exercised exactly as they are in production. Because
 * {@code spring.jpa.hibernate.ddl-auto=validate}, simply starting the context proves
 * the migrations and the entity mappings agree — an entity changed without a matching
 * migration fails here.
 *
 * <p>The container is {@code static} and started once, then reused by every test class
 * that extends this, rather than being recreated per class.
 *
 * <p><b>Requires Docker.</b> When no daemon is reachable these tests are skipped with a
 * reason instead of failing, so the rest of the build still runs on a machine without
 * Docker. The start is guarded for the same purpose: an unguarded {@code start()} in a
 * static initialiser throws {@code ExceptionInInitializerError} while Spring is
 * resolving the {@code @ServiceConnection} field, which surfaces as an unreadable
 * {@code NoClassDefFoundError} on every other test class. CI checks for the daemon in a
 * dedicated step, so these tests can never be silently skipped there.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Import({StubAiConfiguration.class, RecordingEmailConfiguration.class})
@ExtendWith(DockerAvailableCondition.class)
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        if (DockerAvailable.isAvailable()) {
            POSTGRES.start();
        }
    }
}
