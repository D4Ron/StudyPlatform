package com.studyplatform.content.dto.course;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Mirrors {@code CourseRequest} in {@code core/models/course.models.ts}.
 *
 * <p>{@code status}, {@code slug}, and {@code viewCount} are intentionally absent:
 * they are server-controlled and change only through the publish/unpublish endpoints.
 */
@Data
public class CourseRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must be at most 255 characters")
    private String title;

    private String summary;

    @Size(max = 255)
    private String domain;

    /** One of MIDDLE_SCHOOL, HIGH_SCHOOL, UNIVERSITY. Optional. */
    private String level;

    private String coverImageUrl;

    /** The chapter/block document produced by the web editor. */
    private JsonNode content;
}
