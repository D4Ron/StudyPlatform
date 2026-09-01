package com.studyplatform.core.sync;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * A record as the server holds it, sent back to a client so it can reconcile.
 *
 * @param deleted a tombstone. Deletions have to travel as records rather than as
 *                absences, or a client can never tell "deleted elsewhere" from
 *                "not downloaded yet" and the row lives forever on that device.
 */
public record SyncRecord(
        String entityType,
        UUID entityId,
        JsonNode payload,
        Instant updatedAt,
        long version,
        boolean deleted) {

    public static SyncRecord tombstone(String entityType, UUID entityId,
                                       Instant updatedAt, long version) {
        return new SyncRecord(entityType, entityId, null, updatedAt, version, true);
    }
}
