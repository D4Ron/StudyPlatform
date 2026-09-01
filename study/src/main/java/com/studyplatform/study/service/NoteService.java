package com.studyplatform.study.service;

import com.studyplatform.study.dto.note.CreateNoteRequest;
import com.studyplatform.study.dto.note.NoteResponse;
import com.studyplatform.study.dto.note.UpdateNoteRequest;
import com.studyplatform.study.entity.Note;
import com.studyplatform.core.spi.StudyGroupLookup;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.study.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NoteService {

    private final NoteRepository noteRepository;
    private final StudyGroupLookup studyGroups;

    @Transactional
    public NoteResponse create(User user, CreateNoteRequest request) {
        if (request.getGroupId() != null) {
            studyGroups.find(request.getGroupId())
                    .orElseThrow(() -> ApiException.notFound("Group not found"));
            studyGroups.requireMembership(user.getId(), request.getGroupId());
        }

        Note note = Note.builder()
                .author(user)
                .groupId(request.getGroupId())
                .title(request.getTitle())
                .content(request.getContent())
                .sharedWithGroup(request.isSharedWithGroup())
                .build();

        return toResponse(noteRepository.save(note));
    }

    @Transactional
    public NoteResponse update(UUID noteId, UUID userId, UpdateNoteRequest request) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> ApiException.notFound("Note not found"));
        if (!note.getAuthor().getId().equals(userId)) {
            throw ApiException.forbidden("Only the author can edit this note");
        }

        if (request.getTitle() != null) note.setTitle(request.getTitle());
        if (request.getContent() != null) note.setContent(request.getContent());
        if (request.getSharedWithGroup() != null) note.setSharedWithGroup(request.getSharedWithGroup());

        return toResponse(noteRepository.save(note));
    }

    public List<NoteResponse> listMyNotes(UUID userId) {
        return noteRepository.findByAuthorIdAndDeletedFalseOrderByUpdatedAtDesc(userId).stream()
                .map(this::toResponse).toList();
    }

    public List<NoteResponse> listGroupNotes(UUID groupId, UUID userId) {
        studyGroups.requireMembership(userId, groupId);
        return noteRepository.findByGroupIdAndSharedWithGroupTrueAndDeletedFalseOrderByUpdatedAtDesc(groupId).stream()
                .map(this::toResponse).toList();
    }

    public NoteResponse getById(UUID noteId, UUID userId) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> ApiException.notFound("Note not found"));
        if (!note.getAuthor().getId().equals(userId) &&
                (note.getGroupId() == null || !note.isSharedWithGroup())) {
            throw ApiException.forbidden("You do not have access to this note");
        }
        if (note.getGroupId() != null && note.isSharedWithGroup()) {
            studyGroups.requireMembership(userId, note.getGroupId());
        }
        return toResponse(note);
    }

    @Transactional
    public void delete(UUID noteId, UUID userId) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> ApiException.notFound("Note not found"));
        if (!note.getAuthor().getId().equals(userId)) {
            throw ApiException.forbidden("Only the author can delete this note");
        }
        noteRepository.delete(note);
    }

    private NoteResponse toResponse(Note note) {
        return NoteResponse.builder()
                .id(note.getId())
                .title(note.getTitle())
                .content(note.getContent())
                .authorName(note.getAuthor().getFullName())
                .groupId(note.getGroupId())
                .groupName(groupNameOf(note.getGroupId()))
                .sharedWithGroup(note.isSharedWithGroup())
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }
    /**
     * Resolves a group's display name through the port.
     *
     * <p>Costs a lookup per row. Acceptable while both live in one process, and the
     * point at which it stops being acceptable is exactly the point at which this
     * response should carry a denormalised name instead — the port makes that a change
     * here, not across the codebase.
     */
    private String groupNameOf(java.util.UUID groupId) {
        return groupId == null ? null
                : studyGroups.find(groupId)
                        .map(com.studyplatform.core.spi.StudyGroupLookup.GroupSummary::name)
                        .orElse(null);
    }

}
