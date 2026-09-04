package com.studyplatform.core.sync;

import com.studyplatform.core.entity.AppliedSyncOperation;
import com.studyplatform.core.repository.AppliedSyncOperationRepository;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reconciles a client's local changes with the server's.
 *
 * <p>Owns the protocol and nothing else: which records exist, who may touch them, and
 * how a conflict resolves are each the owning module's business, reached through
 * {@link SyncHandler}. That keeps sync from becoming the one component that knows about
 * every feature.
 *
 * <p>Two guarantees the client depends on:
 *
 * <ul>
 *   <li><b>Retries are free.</b> Operation ids are recorded, so re-uploading a batch
 *       whose reply was lost returns the original outcome rather than duplicating
 *       work.</li>
 *   <li><b>One bad record does not sink a batch.</b> Each operation is applied in its
 *       own transaction and reported individually, because a device that has been
 *       offline for a week may push fifty changes and one malformed row must not
 *       strand the rest.</li>
 * </ul>
 */
@Service
@Slf4j
public class SyncService {

    /** How long a client might plausibly still retry an operation. */
    private static final Duration OPERATION_RETENTION = Duration.ofDays(30);

    private final Map<String, SyncHandler> handlers;
    private final AppliedSyncOperationRepository appliedOperations;
    private final SyncService self;

    public SyncService(List<SyncHandler> handlers,
                       AppliedSyncOperationRepository appliedOperations,
                       @org.springframework.context.annotation.Lazy SyncService self) {
        this.handlers = handlers.stream()
                .collect(Collectors.toMap(SyncHandler::entityType, Function.identity()));
        this.appliedOperations = appliedOperations;
        // Self-injected so each operation can commit independently; a plain call would
        // run inside the caller's transaction and lose that isolation.
        this.self = self;

        log.info("Sync handlers registered for: {}", this.handlers.keySet());
    }

    public List<SyncResult> push(User user, List<SyncOperation> operations) {
        List<SyncResult> results = new ArrayList<>(operations.size());

        for (SyncOperation operation : operations) {
            try {
                results.add(self.applyOne(user, operation));
            } catch (Exception e) {
                // Isolated deliberately: the rest of the batch still applies.
                log.warn("Sync operation {} failed: {}", operation.operationId(), e.getMessage());
                results.add(SyncResult.rejected(operation.operationId(),
                        "This change could not be applied."));
            }
        }

        return results;
    }

    /**
     * Applies one operation in its own transaction.
     *
     * <p>{@code REQUIRES_NEW} is what lets a single failure roll back alone. The
     * duplicate check and the write share that transaction, so a crash between them
     * cannot leave an operation marked applied that never was.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public SyncResult applyOne(User user, SyncOperation operation) {
        if (operation.operationId() == null) {
            return SyncResult.rejected(null, "Every operation needs an id.");
        }

        SyncHandler handler = handlers.get(operation.entityType());
        if (handler == null) {
            // A newer client may know record types this server does not. Say so rather
            // than failing the batch, so the client can stop resending it.
            return SyncResult.rejected(operation.operationId(),
                    "This server does not handle '" + operation.entityType() + "'.");
        }

        if (appliedOperations.existsById(operation.operationId())) {
            return SyncResult.duplicate(operation.operationId(), null);
        }

        SyncResult result = handler.apply(operation, user);

        // Only a real application is remembered. Recording a rejection would stop the
        // client ever retrying after the cause is fixed.
        if (result.status() == SyncResult.Status.APPLIED) {
            appliedOperations.save(AppliedSyncOperation.builder()
                    .operationId(operation.operationId())
                    .userId(user.getId())
                    .entityType(operation.entityType())
                    .entityId(operation.entityId())
                    .build());
        }

        return result;
    }

    /** Records per pull. See {@link #pull} for why there is a ceiling at all. */
    public static final int DEFAULT_PAGE_SIZE = 200;
    public static final int MAX_PAGE_SIZE = 500;

    /**
     * One page of everything belonging to the user that changed after {@code since}.
     *
     * <p>Paged, because this platform's users are on metered connections and cheap
     * phones. An unbounded pull hands a device that has been offline for a month every
     * record from that month in a single response — the largest single transfer the app
     * can make, at the worst possible moment, and it has to be held in memory whole at
     * both ends. A page is resumable; a timeout halfway through an unbounded response
     * is not, and leaves the client no way to make progress.
     *
     * <p>Each handler is asked for one record more than the page holds. That extra row
     * is never returned — it exists only to answer "is there more?" without a second
     * count query.
     *
     * @param since null on a first sync
     * @param types restrict to certain record types, or empty for all
     * @param limit requested page size; clamped to {@link #MAX_PAGE_SIZE}
     */
    public SyncPullResponse pull(User user, Instant since, List<String> types, Integer limit) {
        int pageSize = Math.min(
                limit == null || limit <= 0 ? DEFAULT_PAGE_SIZE : limit,
                MAX_PAGE_SIZE);

        List<SyncHandler> selected = types == null || types.isEmpty()
                ? List.copyOf(handlers.values())
                : types.stream()
                        .map(type -> {
                            SyncHandler handler = handlers.get(type);
                            if (handler == null) {
                                throw ApiException.badRequest("Unknown record type: " + type);
                            }
                            return handler;
                        })
                        .toList();

        // Every handler is asked for a full page. Trimming happens after the merge,
        // because a page is a slice of the merged timeline: asking each for a share of
        // the page would starve whichever type happens to have the oldest changes.
        List<SyncRecord> merged = new ArrayList<>();
        for (SyncHandler handler : selected) {
            merged.addAll(handler.changedSince(user, since, pageSize + 1));
        }

        // Sorted across types so the cursor means the same thing for all of them. Nulls
        // first, because a record with no timestamp is as old as a record can be — and
        // sorting them last would put one at the end of a page and make the cursor null,
        // which restarts the whole pull and never terminates.
        merged.sort(Comparator.comparing(
                SyncRecord::updatedAt, Comparator.nullsFirst(Comparator.naturalOrder())));

        if (merged.size() <= pageSize) {
            // Caught up. The server clock is the right cursor: nothing exists between
            // the last record and now to be skipped.
            return SyncPullResponse.builder()
                    .records(List.copyOf(merged))
                    .serverTime(Instant.now())
                    .hasMore(false)
                    .build();
        }

        List<SyncRecord> page = trimToTimestampBoundary(merged, pageSize);
        Instant cursor = page.get(page.size() - 1).updatedAt();

        log.debug("Pull for {} returned {} record(s); more remains", user.getId(), page.size());

        return SyncPullResponse.builder()
                .records(List.copyOf(page))
                .serverTime(cursor)
                .hasMore(true)
                .build();
    }

    /**
     * Cuts a page so it never splits a group of records sharing one timestamp.
     *
     * <p>This is the subtle part of paging a timestamp cursor. The next pull asks for
     * {@code updatedAt > cursor}, so if two records were written in the same instant and
     * the page boundary fell between them, the second would be skipped forever — a
     * silently lost note, and the kind of bug that only appears under load, when
     * simultaneous writes are common.
     *
     * <p>So the page ends at a timestamp boundary rather than at a count. If every record
     * in the page shares a single timestamp there is no boundary to cut at, and the whole
     * run is returned even though it overruns the page: exceeding the limit is a
     * performance cost, and dropping records is data loss.
     */
    private List<SyncRecord> trimToTimestampBoundary(List<SyncRecord> merged, int pageSize) {
        Instant lastIncluded = merged.get(pageSize - 1).updatedAt();

        int end = pageSize;
        while (end > 0 && Objects.equals(merged.get(end - 1).updatedAt(), lastIncluded)) {
            end--;
        }

        if (end == 0) {
            // One timestamp fills the page. Take the entire run rather than losing part
            // of it, and let the cursor move past that instant.
            end = pageSize;
            while (end < merged.size()
                    && Objects.equals(merged.get(end).updatedAt(), lastIncluded)) {
                end++;
            }
        }

        return merged.subList(0, end);
    }

    @Scheduled(cron = "0 45 3 * * *")
    @Transactional
    public void purgeOldOperations() {
        int removed = appliedOperations.deleteAppliedBefore(
                Instant.now().minus(OPERATION_RETENTION));
        if (removed > 0) {
            log.info("Purged {} sync operation records", removed);
        }
    }
}
