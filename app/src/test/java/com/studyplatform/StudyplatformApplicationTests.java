package com.studyplatform;

import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the application against a real PostgreSQL container.
 *
 * <p>This is not a trivial smoke test: with Flyway owning the schema and
 * {@code ddl-auto=validate}, a successful context start proves the migrations
 * produce exactly the schema the entity mappings expect. Adding a field to an entity
 * without a migration breaks this test.
 */
class StudyplatformApplicationTests extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void contextLoadsAndSchemaValidates() {
        // Reaching this point means Flyway migrated and Hibernate validated the mappings.
    }

    @Test
    void baselineMigrationIsApplied() {
        Integer applied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = true",
                Integer.class);

        assertThat(applied)
                .as("at least the V1 baseline should have been applied")
                .isNotNull()
                .isGreaterThanOrEqualTo(1);
    }

    @Test
    void badgesAreSeededOnStartup() {
        // BadgeService seeds default badges via @PostConstruct and must be idempotent.
        Integer badges = jdbc.queryForObject("SELECT COUNT(*) FROM badges", Integer.class);

        assertThat(badges)
                .as("BadgeService should have seeded its default badge set")
                .isNotNull()
                .isGreaterThan(0);
    }
}
