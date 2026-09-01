package com.studyplatform.tournaments.dto;

import lombok.Builder;
import lombok.Data;

/** Result of a trial run. Never contributes to a score. */
@Data
@Builder
public class RunCodeResponse {
    private boolean executed;
    private int passed;
    private int total;
    private String output;
    private String error;
}
