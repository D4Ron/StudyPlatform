package com.studyplatform.tournaments.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class SubmitAnswerRequest {

    @NotNull(message = "Question id is required")
    private UUID questionId;

    /** A chosen option, prose, or source code depending on the question type. */
    private String answer;
}
