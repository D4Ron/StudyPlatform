package com.studyplatform.jobs.dto.job;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Mirrors {@code JobTask} in {@code core/models/job.models.ts} — which names this
 * class explicitly, having been written against a backend contract that did not exist.
 *
 * <p>The same shape is returned when a job is started, listed from
 * {@code GET /api/jobs/mine}, and pushed over {@code /topic/jobs/{userId}}. The web
 * upserts by id across all three, so they must not diverge.
 */
@Data
@Builder
public class JobResponse {
    private UUID id;
    private String type;
    private String status;
    private String title;
    private UUID resultId;
    private String resultType;
    private JsonNode resultPayload;
    private String errorMessage;
    private Instant createdAt;
    private Instant completedAt;
}
