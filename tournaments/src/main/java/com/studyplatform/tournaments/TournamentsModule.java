package com.studyplatform.tournaments;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Assembles the tournaments module, and is the switch that turns it off.
 *
 * <p>Timed competitions, solo or in teams, with a live leaderboard over
 * {@code /topic/tournament/{id}/leaderboard}.
 *
 * <p>This is the module the whole modularisation was aimed at: the flagship feature
 * that had to be genuinely separable. It reads groups through {@code StudyGroupLookup}
 * and reports finished competitions as a domain event, so nothing here is entangled
 * with another feature — set {@code edunova.modules.tournaments.enabled=false} and the
 * deployment simply does not have tournaments.
 */
@Configuration
@ConditionalOnProperty(
        name = "edunova.modules.tournaments.enabled",
        havingValue = "true",
        matchIfMissing = true)
@ComponentScan("com.studyplatform.tournaments")
@EntityScan("com.studyplatform.tournaments.entity")
@EnableJpaRepositories("com.studyplatform.tournaments.repository")
public class TournamentsModule {
}
