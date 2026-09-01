package com.studyplatform.core;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Assembles the core-platform module.
 *
 * <p>Users, authentication, security, storage, email, domain events and every
 * published port.
 *
 * <p>Not switchable: every feature depends on it, so disabling it would leave nothing
 * able to start.
 */
@Configuration
@ComponentScan("com.studyplatform.core")
@EntityScan("com.studyplatform.core.entity")
@EnableJpaRepositories("com.studyplatform.core.repository")
public class CorePlatformModule {
}
