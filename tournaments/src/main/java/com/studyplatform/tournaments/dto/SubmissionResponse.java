package com.studyplatform.tournaments.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class SubmissionResponse {
    private UUID id;
    private UUID questionId;
    private String status;
    private int score;
    private String feedback;
    private Instant submittedAt;
}
