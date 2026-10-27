package com.studyplatform.study.service;

import com.studyplatform.study.dto.document.DocumentResponse;
import com.studyplatform.study.dto.document.DocumentUploadResponse;
import com.studyplatform.study.entity.Document;
import com.studyplatform.core.spi.StudyGroupLookup;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.study.repository.DocumentRepository;
import com.studyplatform.core.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final StorageService storageService;
    private final StudyGroupLookup studyGroups;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "text/plain",
            "text/markdown"
    );

    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024; // 50MB

    // ── Upload ────────────────────────────────────────────────

    @Transactional
    public DocumentUploadResponse upload(MultipartFile file, UUID groupId, User user) {
        validateFile(file);

        if (groupId != null) {
            studyGroups.find(groupId)
                    .orElseThrow(() -> ApiException.notFound("Group not found"));
            studyGroups.requireMembership(user.getId(), groupId);
        }

        // Build storage key: users/{userId}/documents/{uuid}_{filename}
        // or groups/{groupId}/documents/{uuid}_{filename}
        String prefix = groupId != null
                ? "groups/" + groupId + "/documents/"
                : "users/" + user.getId() + "/documents/";
        String key = prefix + UUID.randomUUID() + "_" + sanitizeFilename(file.getOriginalFilename());

        storageService.store(file, key);

        Document doc = Document.builder()
                .uploadedBy(user)
                .groupId(groupId)
                .filename(file.getOriginalFilename())
                .contentType(file.getContentType())
                .storageKey(key)
                .fileSize(file.getSize())
                .build();

        doc = documentRepository.save(doc);
        log.info("Document uploaded: {} by user {}", doc.getFilename(), user.getEmail());

        return DocumentUploadResponse.builder()
                .documentId(doc.getId())
                .filename(doc.getFilename())
                .contentType(doc.getContentType())
                .fileSize(doc.getFileSize())
                .message("Document uploaded successfully")
                .build();
    }

    // ── List ──────────────────────────────────────────────────

    public List<DocumentResponse> listMyDocuments(UUID userId) {
        return documentRepository.findByUploadedByIdAndGroupIdIsNullOrderByUploadedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<DocumentResponse> listGroupDocuments(UUID groupId, UUID userId) {
        studyGroups.requireMembership(userId, groupId);
        return documentRepository.findByGroupIdOrderByUploadedAtDesc(groupId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ── Get one ───────────────────────────────────────────────

    public DocumentResponse getById(UUID documentId, UUID userId) {
        Document doc = findAndAuthorize(documentId, userId);
        return toResponse(doc);
    }

    // ── Download ──────────────────────────────────────────────

    public Resource download(UUID documentId, UUID userId) {
        Document doc = findAndAuthorize(documentId, userId);
        return storageService.loadAsResource(doc.getStorageKey());
    }

    /**
     * The document itself, for another service that is about to read its contents.
     *
     * <p>Applies exactly the rule a download does — the uploader for a personal
     * document, any member for a group one — because handing a document to the AI is
     * a way of reading it. The method this replaced looked the document up by id and
     * nothing else, so anyone holding an id could have another student's private file
     * read and summarised into a guide of their own.
     */
    public Document authorizedEntity(UUID documentId, UUID userId) {
        return findAndAuthorize(documentId, userId);
    }

    // ── Delete ────────────────────────────────────────────────

    @Transactional
    public void delete(UUID documentId, UUID userId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> ApiException.notFound("Document not found"));

        // Only the uploader can delete
        if (!doc.getUploadedBy().getId().equals(userId)) {
            throw ApiException.forbidden("Only the uploader can delete this document");
        }

        storageService.delete(doc.getStorageKey());
        documentRepository.delete(doc);
        log.info("Document deleted: {} by user {}", doc.getFilename(), userId);
    }

    // ── Helpers ───────────────────────────────────────────────

    private Document findAndAuthorize(UUID documentId, UUID userId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> ApiException.notFound("Document not found"));

        // Personal document — only owner can access
        if (doc.getGroupId() == null) {
            if (!doc.getUploadedBy().getId().equals(userId)) {
                throw ApiException.forbidden("You do not have access to this document");
            }
            return doc;
        }

        // Group document — any group member can access
        studyGroups.requireMembership(userId, doc.getGroupId());
        return doc;
    }

    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw ApiException.badRequest("File is empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw ApiException.badRequest("File size exceeds 50MB limit");
        }
        if (file.getContentType() == null || !ALLOWED_TYPES.contains(file.getContentType())) {
            throw ApiException.badRequest(
                    "Unsupported file format. Allowed: PDF, DOCX, DOC, PPTX, PPT, TXT, MD");
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null) return "unnamed";
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private DocumentResponse toResponse(Document doc) {
        return DocumentResponse.builder()
                .id(doc.getId())
                .filename(doc.getFilename())
                .contentType(doc.getContentType())
                .fileSize(doc.getFileSize())
                .summary(doc.getSummary())
                .groupId(doc.getGroupId())
                .groupName(groupNameOf(doc.getGroupId()))
                .uploadedByName(doc.getUploadedBy().getFullName())
                .downloadUrl(storageService.generateDownloadUrl(doc.getStorageKey()))
                .uploadedAt(doc.getUploadedAt())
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
