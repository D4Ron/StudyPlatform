package com.studyplatform.tournaments.dto;

import lombok.Data;

import java.time.Instant;

@Data
public class UpdateDatesRequest {
    private Instant startDate;
    private Instant endDate;
}
