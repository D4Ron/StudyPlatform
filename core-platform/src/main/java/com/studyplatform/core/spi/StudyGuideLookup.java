package com.studyplatform.core.spi;

import com.studyplatform.core.enums.ExpertiseLevel;

import java.util.Optional;
import java.util.UUID;

/**
 * What the rest of the platform is allowed to know about study guides.
 *
 * <p>Four modules were reaching into {@code StudyGuideRepository} directly —
 * assessment to build a quiz from a guide, and gamification, stats, and the teacher
 * dashboard each only to count how many guides a learner has. That is a feature
 * depending on a feature, and it meant study could not be extracted without dragging
 * three unrelated modules along.
 *
 * <p>This is study's published surface. Callers depend on it rather than on the
 * repository, so study stays free to change how guides are stored — or to serve them
 * from somewhere else entirely — without touching a single consumer.
 */
public interface StudyGuideLookup {

    /**
     * How many guides a learner has created. Drives badge thresholds and dashboard
     * counts; deliberately a count rather than a list, since every caller was loading
     * every row only to call {@code size()} on it.
     */
    long countForUser(UUID userId);

    /**
     * Everything assessment needs to build a quiz from a guide.
     *
     * @return empty if no such guide exists
     */
    Optional<GuideSnapshot> find(UUID guideId);

    /**
     * A read-only copy of a guide, detached from study's persistence model.
     *
     * <p>{@code content} is the full generated document, because quiz generation feeds
     * it to the model as prompt input — this is not a lightweight projection, and
     * callers that only need identity should not reach for it.
     *
     * @param topicId   subject the guide belongs to, may be null
     * @param topicName display name of that subject, may be null
     */
    record GuideSnapshot(
            UUID id,
            UUID ownerId,
            UUID topicId,
            String topicName,
            String title,
            String content,
            ExpertiseLevel expertiseLevel) {
    }
}
