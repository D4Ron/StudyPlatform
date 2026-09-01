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

    /**
     * Everything belonging to the user that changed after {@code since}.
     *
     * @param since null on a first sync
     * @param types restrict to certain record types, or empty for all
     */
    public List<SyncRecord> pull(User user, Instant since, List<String> types) {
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

        List<SyncRecord> records = new ArrayList<>();
        for (SyncHandler handler : selected) {
            records.addAll(handler.changedSince(user, since));
        }
        return records;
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
