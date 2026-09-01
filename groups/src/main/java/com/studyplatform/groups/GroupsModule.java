package com.studyplatform.groups;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Assembles the groups module, and is the switch that turns it off.
 *
 * <p>Study groups: membership, chat, shared notes, work sessions, and the group
 * WebSocket topics.
 *
 * <p>Set {@code edunova.modules.groups.enabled=false} and none of this module's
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
        name = "edunova.modules.groups.enabled",
        havingValue = "true",
        matchIfMissing = true)
@ComponentScan("com.studyplatform.groups")
@EntityScan("com.studyplatform.groups.entity")
@EnableJpaRepositories("com.studyplatform.groups.repository")
public class GroupsModule {
}
