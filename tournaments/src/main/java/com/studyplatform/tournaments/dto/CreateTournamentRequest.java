package com.studyplatform.tournaments.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class CreateTournamentRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255)
    private String title;

    private String description;

    @Size(max = 255)
    private String topic;

    /** Scope to a study group. The creator must be a member. */
    private UUID groupId;

    private boolean teamsAllowed;

    private Instant startDate;
    private Instant endDate;
}
