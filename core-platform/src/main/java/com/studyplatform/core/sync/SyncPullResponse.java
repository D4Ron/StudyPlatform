package com.studyplatform.core.sync;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class SyncPullResponse {
    private List<SyncRecord> records;
    /** Cursor for the next pull. Server clock, for the same reason as on push. */
    private Instant serverTime;
}
