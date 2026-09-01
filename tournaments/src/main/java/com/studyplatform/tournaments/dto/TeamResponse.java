package com.studyplatform.tournaments.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class TeamResponse {
    private UUID id;
    private String name;
    private String joinCode;
    private UUID captainId;
    private int memberCount;
}
