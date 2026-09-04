package com.studyplatform.core.sync;

import com.studyplatform.core.entity.User;

import java.time.Instant;
import java.util.List;

/**
 * How one module takes part in synchronisation.
 *
 * <p>Sync has to reach into every feature that holds offline-editable data, which is
 * exactly the coupling the module boundaries exist to prevent. So the kernel owns the
 * protocol and each module implements this for its own records: sync knows nothing
 * about notes or quizzes, and neither feature knows anything about sync beyond the
 * shape of a record.
 *
 * <p>Implementations are responsible for authorisation. The service passes the
 * authenticated user; a handler must refuse to apply an operation to a record that
 * user does not own, because an operation id and an entity id both come from the
 * client and neither proves anything.
 */
public interface SyncHandler {

    /** Discriminator used in the wire protocol, e.g. {@code note}. Must be stable. */
    String entityType();

    /**
     * Applies one uploaded change.
     *
     * <p>Must be idempotent in spirit even though duplicates are filtered upstream: a
     * handler that cannot apply an operation should reject it rather than throw.
     */
    SyncResult apply(SyncOperation operation, User user);

    /**
     * Records of this type belonging to the user that changed after {@code since},
     * tombstones included, oldest first.
     *
     * <p><strong>Ordered by {@code updatedAt} ascending, and no more than
     * {@code limit}.</strong> Both matter. Ascending order plus a limit is what makes the
     * response resumable: the client takes the last record's timestamp as its next
     * cursor and asks again. Returning newest-first, or ignoring the limit, means a
     * device that has been offline for a month downloads a month of records in one
     * response — on a metered connection, onto a phone that may not have the memory to
     * hold it.
     *
     * @param since null on a first sync, meaning "everything"
     * @param limit maximum records to return; callers pass a bounded value
     */
    List<SyncRecord> changedSince(User user, Instant since, int limit);
}
