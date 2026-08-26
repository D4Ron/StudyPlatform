package com.studyplatform.jobs.enums;

/**
 * Kinds of long-running background work the task tray can display.
 *
 * <p>Matched by the web client's {@code JobType} union in
 * {@code core/models/job.models.ts}.
 */
public enum JobType {
    GUIDE_GENERATION,
    QUIZ_GENERATION,
    QUIZ_FROM_GUIDE,
    GUIDE_TRANSLATION,
    RECOMMENDATIONS
}
