package com.studyplatform.study.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.sync.*;
import com.studyplatform.study.entity.Note;
import com.studyplatform.study.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Notes over sync — the canonical offline case: written on a phone with no signal and
 * reconciled later.
 *
 * <p>Conflicts resolve last-write-wins on the client's own timestamp. That is the right
 * policy here specifically because a note has one author: two devices in conflict are
 * the same person, and the later edit is the one they meant. It would be the wrong
 * policy for anything with several writers, which is why the choice is made per record
 * type rather than centrally.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NoteSyncHandler implements SyncHandler {

    private final NoteRepository noteRepository;
    private final ObjectMapper objectMapper;

    @Override
    public String entityType() {
        return "note";
    }

    @Override
    public SyncResult apply(SyncOperation operation, User user) {
        Optional<Note> existing = noteRepository.findById(operation.entityId());

        // Ownership is checked against the stored row, never against the payload: both
        // the entity id and its contents came from the client.
        if (existing.isPresent()
                && !existing.get().getAuthor().getId().equals(user.getId())) {
            return SyncResult.rejected(operation.operationId(),
                    "That note belongs to someone else.");
        }

        return switch (operation.type()) {
            case CREATE, UPDATE -> upsert(operation, user, existing);
            case DELETE -> softDelete(operation, existing);
        };
    }

    private SyncResult upsert(SyncOperation operation, User user, Optional<Note> existing) {
        JsonNode payload = operation.payload();
        if (payload == null) {
            return SyncResult.rejected(operation.operationId(), "A note needs content.");
        }

        Note note = existing.orElseGet(() -> Note.builder()
                .id(operation.entityId())
                .author(user)
                .build());

        if (existing.isPresent() && isServerNewer(note, operation)) {
            // The server's copy wins, and the client is handed it so the user sees the
            // version that survived rather than silently losing an edit.
            return SyncResult.conflict(operation.operationId(), toRecord(note));
        }

        note.setTitle(payload.path("title").asText(""));
        note.setContent(payload.path("content").asText(""));
        note.setSharedWithGroup(payload.path("sharedWithGroup").asBoolean(false));
        if (payload.hasNonNull("groupId")) {
            note.setGroupId(java.util.UUID.fromString(payload.get("groupId").asText()));
        }
        note.setDeleted(false);
        note.setDeletedAt(null);

        return SyncResult.applied(operation.operationId(), toRecord(noteRepository.save(note)));
    }

    private SyncResult softDelete(SyncOperation operation, Optional<Note> existing) {
        if (existing.isEmpty()) {
            // Deleting something the server never had is the outcome the client wanted.
            return SyncResult.applied(operation.operationId(),
                    SyncRecord.tombstone(entityType(), operation.entityId(), Instant.now(), 0));
        }

        Note note = existing.get();
        note.setDeleted(true);
        note.setDeletedAt(Instant.now());

        return SyncResult.applied(operation.operationId(), toRecord(noteRepository.save(note)));
    }

    /** A server edit made after the client's counts as newer. */
    private boolean isServerNewer(Note note, SyncOperation operation) {
        return operation.clientUpdatedAt() != null
                && note.getUpdatedAt() != null
                && note.getUpdatedAt().isAfter(operation.clientUpdatedAt());
    }

    @Override
    public List<SyncRecord> changedSince(User user, Instant since, int limit) {
        var page = org.springframework.data.domain.PageRequest.of(0, limit);
        List<Note> changed = since == null
                ? noteRepository.findByAuthorIdOrderByUpdatedAtAsc(user.getId(), page)
                : noteRepository.findByAuthorIdAndUpdatedAtAfterOrderByUpdatedAtAsc(
                        user.getId(), since, page);

        return changed.stream().map(this::toRecord).toList();
    }

    private SyncRecord toRecord(Note note) {
        if (note.isDeleted()) {
            return SyncRecord.tombstone(entityType(), note.getId(),
                    note.getUpdatedAt(), note.getVersion());
        }

        var payload = objectMapper.createObjectNode();
        payload.put("title", note.getTitle());
        payload.put("content", note.getContent());
        payload.put("sharedWithGroup", note.isSharedWithGroup());
        if (note.getGroupId() != null) {
            payload.put("groupId", note.getGroupId().toString());
        }

        return new SyncRecord(entityType(), note.getId(), payload,
                note.getUpdatedAt(), note.getVersion(), false);
    }
}
