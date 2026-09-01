package com.studyplatform.tournaments.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/** One row of the live leaderboard. */
@Data
@Builder
public class LeaderboardEntryResponse {
    private int rank;
    private UUID participantId;
    private UUID userId;
    private String displayName;
    private UUID teamId;
    private String teamName;
    private int score;
    private int answered;
}
