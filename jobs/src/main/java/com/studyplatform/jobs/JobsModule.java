package com.studyplatform.jobs;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Assembles the jobs module, and is the switch that turns it off.
 *
 * <p>Background job tracking for work too slow to hold a request open.
 *
 * <p>Set {@code edunova.modules.jobs.enabled=false} and none of this module's
 * beans, entities, repositories or endpoints are registered — the deployment simply
 * does not have the feature. That works only because nothing outside reaches into it:
 * every crossing is a published port or a domain event, so there is no compile-time
 * reference left to dangle.
 *
 * <p>A module whose port another <em>enabled</em> module consumes cannot be switched
 * off — startup fails with the missing bean, which is the correct and loud outcome.
 */
@Configuration
@ConditionalOnProperty(
        name = "edunova.modules.jobs.enabled",
        havingValue = "true",
        matchIfMissing = true)
@ComponentScan("com.studyplatform.jobs")
@EntityScan("com.studyplatform.jobs.entity")
@EnableJpaRepositories("com.studyplatform.jobs.repository")
public class JobsModule {
}
