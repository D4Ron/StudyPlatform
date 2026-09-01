package com.studyplatform.tournaments.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddQuestionRequest {

    /** MCQ, TRUE_FALSE, CODE_IMAGE, ESSAY or CODE_CHALLENGE. */
    @NotBlank(message = "Question type is required")
    private String type;

    /** Type-specific body, exactly as the authoring screen produces it. */
    @NotNull(message = "Question payload is required")
    private JsonNode payload;

    @Min(value = 1, message = "A question must be worth at least one point")
    private int points = 10;

    private int position;
}
