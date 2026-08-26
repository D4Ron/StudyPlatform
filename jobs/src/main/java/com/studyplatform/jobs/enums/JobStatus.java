package com.studyplatform.jobs.enums;

/**
 * Lifecycle of a background job. Matched by {@code JobStatus} in
 * {@code core/models/job.models.ts}, where PENDING and RUNNING are both treated as
 * "active" by the task tray.
 */
public enum JobStatus {
    PENDING,
    RUNNING,
    COMPLETED,
    FAILED
}
