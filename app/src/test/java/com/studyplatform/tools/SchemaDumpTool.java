package com.studyplatform.tools;

import jakarta.persistence.Entity;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.boot.spi.MetadataImplementor;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.util.HashMap;
import java.util.Map;

/**
 * Developer tool, not a test — writes the DDL Hibernate expects for the current entity
 * mappings to {@code target/generated-schema.sql}, offline and without a database.
 *
 * <p>Use it when writing a migration: generate the expected DDL, then check the new
 * migration against it. It is the fastest way to confirm a migration and its entities
 * agree, and it works on a machine with no Docker daemon, where the Testcontainers
 * suite cannot run.
 *
 * <pre>{@code
 * ./mvnw test -Dtest=SchemaDumpTool -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false
 * }</pre>
 *
 * <p>{@code @Disabled} so it does not run in CI, where
 * {@code StudyplatformApplicationTests} proves the same thing more thoroughly by
 * booting against a real PostgreSQL with {@code ddl-auto=validate}.
 */
@Disabled("Developer tool — run explicitly with -Dtest=SchemaDumpTool")
class SchemaDumpTool {

    @Test
    void dumpSchema() {
        Map<String, Object> settings = new HashMap<>();
        settings.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");

        // Spring Boot applies these by default, turning `xpReward` into `xp_reward`.
        // Without them this tool emits camelCase column names and happily "verifies"
        // migrations the running application will reject at startup.
        settings.put("hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
        settings.put("hibernate.implicit_naming_strategy",
                "org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy");
        settings.put("hibernate.boot.allow_jdbc_metadata_access", "false");
        settings.put("hibernate.format_sql", "true");
        settings.put("hibernate.hbm2ddl.delimiter", ";");
        settings.put("jakarta.persistence.schema-generation.scripts.action", "create");
        settings.put("jakarta.persistence.schema-generation.scripts.create-target",
                "target/generated-schema.sql");

        StandardServiceRegistry registry =
                new StandardServiceRegistryBuilder().applySettings(settings).build();

        MetadataSources sources = new MetadataSources(registry);
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
        // Scan the whole base package, not just one entity package: entities live in
        // com.studyplatform.core.entity as well as com.studyplatform.entity, and
        // missing one makes Hibernate fail on the first association that crosses
        // modules rather than quietly producing a partial schema.
        var entities = new java.util.concurrent.atomic.AtomicInteger();
        scanner.findCandidateComponents("com.studyplatform").forEach(bd -> {
            entities.incrementAndGet();
            try {
                sources.addAnnotatedClass(Class.forName(bd.getBeanClassName()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        });

        MetadataImplementor metadata = (MetadataImplementor) sources.buildMetadata();
        metadata.validate();
        SchemaManagementToolCoordinator.process(metadata, registry, settings, action -> {});

        // Print the absolute path and fail loudly if nothing was produced — comparing a
        // stale file from a previous run reports a clean match that means nothing.
        java.io.File out = new java.io.File("target/generated-schema.sql");
        if (!out.isFile()) {
            throw new IllegalStateException("No schema written to " + out.getAbsolutePath());
        }
        System.out.println("Schema written to " + out.getAbsolutePath()
                + " (" + entities.get() + " entities)");
    }
}
