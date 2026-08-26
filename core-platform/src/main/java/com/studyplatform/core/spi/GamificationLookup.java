package com.studyplatform.core.spi;

import java.util.List;
import java.util.UUID;

/**
 * What the rest of the platform is allowed to know about a learner's progress.
 *
 * <p>Gamification owns XP and levels, but the dashboard, the teacher view, and the
 * recommendation engine all need to read them. Without this they reached into
 * {@code XpLogRepository} directly, which is a feature depending on a feature.
 *
 * <p>Rewards travel <em>out</em> of gamification through this port and <em>in</em>
 * through {@code LearningActivityEvent}: reads pull, writes are pushed. Nothing outside
 * gamification decides what an activity is worth.
 */
public interface GamificationLookup {

    /** The learner's level, starting at 1; 1 for a user with no recorded activity. */
    int levelFor(UUID userId);

    /** Total XP earned across every source. */
    int totalXpFor(UUID userId);

    /**
     * XP grouped by subject, for progress breakdowns.
     *
     * <p>Returns typed rows rather than the {@code Object[]} the underlying projection
     * produces — callers should not have to know the column order of someone else's
     * query.
     */
    List<TopicXp> xpByTopicFor(UUID userId);

    /**
     * Most recent XP awards, newest first — the dashboard's activity feed.
     *
     * <p>Flattened here rather than exposing {@code XpLog}: an entity would let callers
     * navigate into gamification's model and back out into topics.
     */
    List<XpAward> recentActivityFor(UUID userId, int limit);

    record TopicXp(String topic, long xp) {}

    /**
     * @param source    what earned it, e.g. QUIZ_COMPLETED
     * @param topicName subject it related to, may be null
     */
    record XpAward(String source, String topicName, int xp, java.time.Instant earnedAt) {}
}
