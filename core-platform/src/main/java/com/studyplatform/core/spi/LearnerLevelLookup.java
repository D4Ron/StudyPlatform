package com.studyplatform.core.spi;

import java.util.UUID;

/**
 * Reads a learner's current level.
 *
 * <p>Events handle one-way notifications, but a caller that needs an answer back cannot
 * use them. The teacher dashboard shows each student's level, and calling gamification
 * directly would be a feature depending on a feature.
 *
 * <p>So the port is declared in the shared kernel and gamification supplies the
 * implementation: callers depend on this interface, not on whoever satisfies it. That
 * keeps the dependency pointing at the kernel from both sides, and lets levels be
 * served from somewhere else entirely — a cache, a read model, another service — with
 * no change to the callers.
 */
public interface LearnerLevelLookup {

    /**
     * @return the learner's level, starting at 1; 1 for a user with no recorded activity
     */
    int levelFor(UUID userId);
}
