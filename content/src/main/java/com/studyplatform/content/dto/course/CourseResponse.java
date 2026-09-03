package com.studyplatform.content.dto.course;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/**
 * Mirrors {@code Course} in {@code core/models/course.models.ts}.
 * Field names must stay in sync with the web client.
 */
@Data
@Builder
public class CourseResponse {
    private UUID id;
    private String title;
    private String slug;
    private String summary;
    private String domain;
    private String level;
    private String coverImageUrl;
    private JsonNode content;
    private String status;
    private int viewCount;
    private UUID authorId;
    private String authorName;
    private Instant publishedAt;
    private Instant createdAt;
    private Instant updatedAt;

    /**
     * Where seeded material came from, and under what licence.
     *
     * <p>Carried on the response because attribution is a condition of CC BY, not a
     * nicety: a reader that shows the text without naming its source is a licence
     * breach. The entity has stored these since the seed library landed, but nothing
     * exposed them, so no client could satisfy the condition.
     *
     * <p>Null for a course a person wrote — there is nobody to attribute but the author,
     * who is already named.
     */
    private String sourceName;
    private String sourceUrl;
    private String licence;

    /** True for library material installed by the seeder rather than authored here. */
    private boolean seed;
}
