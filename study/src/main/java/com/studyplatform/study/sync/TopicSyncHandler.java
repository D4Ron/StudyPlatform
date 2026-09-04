package com.studyplatform.study.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.sync.*;
import com.studyplatform.study.entity.Topic;
import com.studyplatform.study.repository.TopicRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Topics over sync.
 *
 * <p>Same last-write-wins policy as notes, and for the same reason: a topic belongs to
 * one student, so two devices in conflict are the same person and the later edit is the
 * one they meant.
 *
 * <p>The one wrinkle is the unique constraint on {@code (user_id, name)}. Two devices
 * offline can each create "Organic Chemistry" with different ids, and the second upload
 * would otherwise fail on the constraint and be retried forever. It is reported as a
 * rejection with an explanation instead — a duplicate name is a real answer, not a
 * transient error, and the device stops asking.
 */
@Component
@RequiredArgsConstructor
public class TopicSyncHandler implements SyncHandler {

    private final TopicRepository topicRepository;
    private final ObjectMapper objectMapper;

    @Override
    public String entityType() {
        return "topic";
    }

    @Override
    public SyncResult apply(SyncOperation operation, User user) {
        Optional<Topic> existing = topicRepository.findById(operation.entityId());

        // Checked against the stored row, never the payload: the entity id and its
        // contents both came from the client and neither proves anything.
        if (existing.isPresent()
                && !existing.get().getUser().getId().equals(user.getId())) {
            return SyncResult.rejected(operation.operationId(),
                    "That topic belongs to someone else.");
        }

        return switch (operation.type()) {
            case CREATE, UPDATE -> upsert(operation, user, existing);
            case DELETE -> softDelete(operation, existing);
        };
    }

    private SyncResult upsert(SyncOperation operation, User user, Optional<Topic> existing) {
        JsonNode payload = operation.payload();
        if (payload == null || !payload.hasNonNull("name")) {
            return SyncResult.rejected(operation.operationId(), "A topic needs a name.");
        }

        String name = payload.get("name").asText().trim();
        if (name.isEmpty()) {
            return SyncResult.rejected(operation.operationId(), "A topic needs a name.");
        }

        if (existing.isPresent() && isServerNewer(existing.get(), operation)) {
            return SyncResult.conflict(operation.operationId(), toRecord(existing.get()));
        }

        // A different row already holds this name for this user — two devices named the
        // same subject while both were offline. Reject rather than retry: the constraint
        // will refuse it every time, and the device needs to be told to stop.
        Optional<Topic> byName = topicRepository.findByUserIdAndNameIgnoreCase(user.getId(), name);
        if (byName.isPresent() && !byName.get().getId().equals(operation.entityId())) {
            return SyncResult.rejected(operation.operationId(),
                    "You already have a topic called \"" + name + "\".");
        }

        Topic topic = existing.orElseGet(() -> Topic.builder()
                .id(operation.entityId())
                .user(user)
                .build());

        topic.setName(name);
        topic.setSpecificity(payload.hasNonNull("specificity")
                ? payload.get("specificity").asText() : null);
        topic.setDeleted(false);
        topic.setDeletedAt(null);

        return SyncResult.applied(operation.operationId(),
                toRecord(topicRepository.save(topic)));
    }

    private SyncResult softDelete(SyncOperation operation, Optional<Topic> existing) {
        if (existing.isEmpty()) {
            // Deleting something the server never had is the outcome the client wanted.
            return SyncResult.applied(operation.operationId(),
                    SyncRecord.tombstone(entityType(), operation.entityId(), Instant.now(), 0));
        }

        Topic topic = existing.get();
        topic.setDeleted(true);
        topic.setDeletedAt(Instant.now());

        return SyncResult.applied(operation.operationId(),
                toRecord(topicRepository.save(topic)));
    }

    private boolean isServerNewer(Topic topic, SyncOperation operation) {
        return operation.clientUpdatedAt() != null
                && topic.getUpdatedAt() != null
                && topic.getUpdatedAt().isAfter(operation.clientUpdatedAt());
    }

    @Override
    public List<SyncRecord> changedSince(User user, Instant since, int limit) {
        var page = org.springframework.data.domain.PageRequest.of(0, limit);
        List<Topic> changed = since == null
                ? topicRepository.findByUserIdOrderByUpdatedAtAsc(user.getId(), page)
                : topicRepository.findByUserIdAndUpdatedAtAfterOrderByUpdatedAtAsc(
                        user.getId(), since, page);

        return changed.stream().map(this::toRecord).toList();
    }

    private SyncRecord toRecord(Topic topic) {
        if (topic.isDeleted()) {
            return SyncRecord.tombstone(entityType(), topic.getId(),
                    topic.getUpdatedAt(), topic.getVersion());
        }

        var payload = objectMapper.createObjectNode();
        payload.put("name", topic.getName());
        if (topic.getSpecificity() != null) {
            payload.put("specificity", topic.getSpecificity());
        }

        return new SyncRecord(entityType(), topic.getId(), payload,
                topic.getUpdatedAt(), topic.getVersion(), false);
    }
}
