package com.studyplatform.tournaments.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

/** A trial run of a code answer. Produces no score and no submission. */
@Data
public class RunCodeRequest {

    @NotNull(message = "Question id is required")
    private UUID questionId;

    private String code;

    /** Optional ad-hoc stdin, for the entrant's own experimentation. */
    private String stdin;
}
