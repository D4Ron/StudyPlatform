package com.studyplatform.core.sync;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * Per-operation outcomes plus a cursor.
 *
 * @param serverTime the cursor to use on the next pull. Taken from the server clock
 *                   because device clocks drift, and a cursor derived from a fast
 *                   client clock would skip records written in the gap.
 */
@Data
@Builder
public class SyncPushResponse {
    private List<SyncResult> results;
    private Instant serverTime;
}
