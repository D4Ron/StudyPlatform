package com.studyplatform.core.sync;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class SyncPullResponse {
    private List<SyncRecord> records;

    /**
     * Cursor for the next pull.
     *
     * <p>When {@link #hasMore} is true this is the last record's own timestamp, not the
     * server clock: the page stopped mid-history and the next one has to resume exactly
     * where this one ended. Using the server clock there would skip everything between
     * the last returned record and now.
     *
     * <p>When the client is caught up it is the server clock, which is correct because
     * nothing between the last record and now exists to be skipped.
     */
    private Instant serverTime;

    /**
     * True when the page was cut short and another pull is needed.
     *
     * <p>A device offline for a month has more history than belongs in one response.
     * Without this flag the client cannot tell "you are up to date" from "here is the
     * first slice", and would stop having downloaded a fraction of its own data.
     */
    private boolean hasMore;
}
