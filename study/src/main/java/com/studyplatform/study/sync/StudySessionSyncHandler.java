package com.studyplatform.study.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.sync.*;
import com.studyplatform.study.entity.StudySession;
import com.studyplatform.study.entity.Topic;
import com.studyplatform.study.repository.StudySessionRepository;
import com.studyplatform.study.repository.TopicRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Study sessions over sync.
 *
 * <p>The most offline-shaped record in the app: a session is recorded while the student
 * is actually working, which is precisely when they are least likely to have signal. If
 * anything has to survive being written with no connection, it is this.
 */
@Component
@RequiredArgsConstructor
public class StudySessionSyncHandler implements SyncHandler {

    private final StudySessionRepository sessionRepository;
    private final TopicRepository topicRepository;
    private final ObjectMapper objectMapper;

    @Override
    public String entityType() {
        return "study-session";
    }

    @Override
    public SyncResult apply(SyncOperation operation, User user) {
        Optional<StudySession> existing = sessionRepository.findById(operation.entityId());

        if (existing.isPresent()
                && !existing.get().getUser().getId().equals(user.getId())) {
            return SyncResult.rejected(operation.operationId(),
                    "That session belongs to someone else.");
        }

        return switch (operation.type()) {
            case CREATE, UPDATE -> upsert(operation, user, existing);
            case DELETE -> softDelete(operation, existing);
        };
    }

    private SyncResult upsert(SyncOperation operation, User user,
                              Optional<StudySession> existing) {
        JsonNode payload = operation.payload();
        if (payload == null || !payload.hasNonNull("startTime")) {
            return SyncResult.rejected(operation.operationId(),
                    "A session needs a start time.");
        }

        Instant startTime;
        try {
            startTime = Instant.parse(payload.get("startTime").asText());
        } catch (Exception e) {
            return SyncResult.rejected(operation.operationId(),
                    "That session's start time could not be read.");
        }

        if (existing.isPresent() && isServerNewer(existing.get(), operation)) {
            return SyncResult.conflict(operation.operationId(), toRecord(existing.get()));
        }

        StudySession session = existing.orElseGet(() -> StudySession.builder()
                .id(operation.entityId())
                .user(user)
                .build());

        session.setStartTime(startTime);
        session.setEndTime(parseOrNull(payload, "endTime"));
        session.setFocusScore(payload.path("focusScore").asInt(0));
        session.setActivity(payload.hasNonNull("activity")
                ? payload.get("activity").asText() : null);
        session.setTopic(resolveTopic(payload, user));
        session.setDeleted(false);
        session.setDeletedAt(null);

        return SyncResult.applied(operation.operationId(),
                toRecord(sessionRepository.save(session)));
    }

    /**
     * Links the session to its topic, if the topic has arrived.
     *
     * <p>A session and the topic it belongs to can be created in the same offline batch,
     * and the batch is applied in order — but one bad operation must not strand the
     * other, so the topic may genuinely be absent. An unlinked session is still a
     * correct record of time spent; refusing it would lose the study time entirely over
     * a missing label.
     */
    private Topic resolveTopic(JsonNode payload, User user) {
        if (!payload.hasNonNull("topicId")) {
            return null;
        }
        try {
            UUID topicId = UUID.fromString(payload.get("topicId").asText());
            return topicRepository.findById(topicId)
                    .filter(t -> t.getUser().getId().equals(user.getId()))
                    .filter(t -> !t.isDeleted())
                    .orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Instant parseOrNull(JsonNode payload, String field) {
        if (!payload.hasNonNull(field)) {
            return null;
        }
        try {
            return Instant.parse(payload.get(field).asText());
        } catch (Exception e) {
            return null;
        }
    }

    private SyncResult softDelete(SyncOperation operation, Optional<StudySession> existing) {
        if (existing.isEmpty()) {
            return SyncResult.applied(operation.operationId(),
                    SyncRecord.tombstone(entityType(), operation.entityId(), Instant.now(), 0));
        }

        StudySession session = existing.get();
        session.setDeleted(true);
        session.setDeletedAt(Instant.now());

        return SyncResult.applied(operation.operationId(),
                toRecord(sessionRepository.save(session)));
    }

    private boolean isServerNewer(StudySession session, SyncOperation operation) {
        return operation.clientUpdatedAt() != null
                && session.getUpdatedAt() != null
                && session.getUpdatedAt().isAfter(operation.clientUpdatedAt());
    }

    @Override
    public List<SyncRecord> changedSince(User user, Instant since, int limit) {
        var page = org.springframework.data.domain.PageRequest.of(0, limit);
        List<StudySession> changed = since == null
                ? sessionRepository.findByUserIdOrderByUpdatedAtAsc(user.getId(), page)
                : sessionRepository.findByUserIdAndUpdatedAtAfterOrderByUpdatedAtAsc(
                        user.getId(), since, page);

        return changed.stream().map(this::toRecord).toList();
    }

    private SyncRecord toRecord(StudySession session) {
        if (session.isDeleted()) {
            return SyncRecord.tombstone(entityType(), session.getId(),
                    session.getUpdatedAt(), session.getVersion());
        }

        var payload = objectMapper.createObjectNode();
        payload.put("startTime", session.getStartTime().toString());
        if (session.getEndTime() != null) {
            payload.put("endTime", session.getEndTime().toString());
        }
        payload.put("focusScore", session.getFocusScore());
        if (session.getActivity() != null) {
            payload.put("activity", session.getActivity());
        }
        if (session.getTopic() != null) {
            payload.put("topicId", session.getTopic().getId().toString());
        }

        return new SyncRecord(entityType(), session.getId(), payload,
                session.getUpdatedAt(), session.getVersion(), false);
    }
}
