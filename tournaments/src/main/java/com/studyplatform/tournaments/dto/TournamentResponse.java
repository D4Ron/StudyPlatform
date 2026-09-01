package com.studyplatform.tournaments.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

/** A tournament as the web client renders it. */
@Data
@Builder
public class TournamentResponse {
    private UUID id;
    private String title;
    private String description;
    private String topic;
    private String status;
    private UUID groupId;
    private boolean teamsAllowed;
    private String inviteToken;
    private Instant startDate;
    private Instant endDate;
    private int questionCount;
    private int participantCount;
    private String createdByName;
    /** Whether the caller has joined - drives the join/compete button. */
    private boolean joined;
    private Instant createdAt;
}
