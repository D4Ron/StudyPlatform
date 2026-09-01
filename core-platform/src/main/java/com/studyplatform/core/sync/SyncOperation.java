package com.studyplatform.core.sync;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * One change a client made while it was the only thing that knew about it.
 *
 * @param operationId  client-generated, and the reason a retry is safe. A phone that
 *                     uploads, loses the reply, and uploads again must not create the
 *                     record twice — the server remembers which operation ids it has
 *                     already applied and returns the original outcome for a repeat.
 * @param entityType   which module owns this record, e.g. {@code note}
 * @param entityId     assigned on the device at creation time, so a record has its
 *                     final identity before it has ever been online and nothing needs
 *                     re-keying after upload
 * @param type         what happened to it
 * @param payload      the record's fields; ignored for {@link Type#DELETE}
 * @param clientUpdatedAt when the change was made on the device — used to resolve
 *                     conflicts, not to timestamp the row
 */
public record SyncOperation(
        UUID operationId,
        String entityType,
        UUID entityId,
        Type type,
        JsonNode payload,
        Instant clientUpdatedAt) {

    public enum Type {
        CREATE,
        UPDATE,
        /** Soft delete — the row survives so the deletion can propagate to other devices. */
        DELETE
    }
}
