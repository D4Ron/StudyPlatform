package com.studyplatform.core.sync;

import java.util.UUID;

/**
 * What became of one uploaded operation.
 *
 * <p>Reported per operation rather than failing the whole batch: a phone that has been
 * offline for a week may push fifty changes, and one bad record must not strand the
 * other forty-nine.
 */
public record SyncResult(
        UUID operationId,
        Status status,
        SyncRecord record,
        String message) {

    public enum Status {
        APPLIED,
        /** Already seen. The original outcome is returned, so retries are free. */
        DUPLICATE,
        /** The server's copy was newer and won. The client should take `record`. */
        CONFLICT,
        REJECTED
    }

    public static SyncResult applied(UUID operationId, SyncRecord record) {
        return new SyncResult(operationId, Status.APPLIED, record, null);
    }

    public static SyncResult duplicate(UUID operationId, SyncRecord record) {
        return new SyncResult(operationId, Status.DUPLICATE, record,
                "Already applied.");
    }

    public static SyncResult conflict(UUID operationId, SyncRecord serverRecord) {
        return new SyncResult(operationId, Status.CONFLICT, serverRecord,
                "The server has a newer version of this record.");
    }

    public static SyncResult rejected(UUID operationId, String message) {
        return new SyncResult(operationId, Status.REJECTED, null, message);
    }
}
