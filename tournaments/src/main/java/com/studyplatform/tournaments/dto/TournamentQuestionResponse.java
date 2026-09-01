package com.studyplatform.tournaments.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * A question as sent to an entrant.
 *
 * <p>The payload here has had its answer removed. Authors see the stored payload
 * through a different path.
 */
@Data
@Builder
public class TournamentQuestionResponse {
    private UUID id;
    private String type;
    private JsonNode payload;
    private int points;
    private int position;
    /** True once the caller has answered - the UI locks the question. */
    private boolean answered;
}
