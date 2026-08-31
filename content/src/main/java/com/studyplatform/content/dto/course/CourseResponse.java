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
}
