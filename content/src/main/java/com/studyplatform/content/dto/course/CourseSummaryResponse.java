package com.studyplatform.content.dto.course;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Mirrors {@code CourseSummary} in {@code core/models/course.models.ts} — the
 * projection used for catalog and teacher-list cards. Deliberately omits
 * {@code content}, which is large and unused by card views.
 */
@Data
@Builder
public class CourseSummaryResponse {
    private UUID id;
    private String title;
    private String slug;
    private String summary;
    private String domain;
    private String level;
    private String coverImageUrl;
    private String status;
    private int viewCount;
    private int chapterCount;
    private String authorName;
    private Instant publishedAt;
    private Instant updatedAt;

    /**
     * Enough attribution for a catalogue card. The full licence and link travel with
     * the course itself, where the content is actually read.
     */
    private String sourceName;
    private boolean seed;
}
