package com.studyplatform.support;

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
 * <p>The container is {@code static}, so one instance is reused across every test
 * class that extends this, rather than one per class.
 *
 * <p>Requires a running Docker daemon.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
@Import({StubAiConfiguration.class, RecordingEmailConfiguration.class})
public abstract class AbstractIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }
}
