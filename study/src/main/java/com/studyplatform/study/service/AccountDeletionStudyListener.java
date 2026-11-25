package com.studyplatform.study.service;

import com.studyplatform.core.event.AccountDeletedEvent;
import com.studyplatform.core.storage.StorageService;
import com.studyplatform.study.entity.Document;
import com.studyplatform.study.entity.Note;
import com.studyplatform.study.repository.DocumentRepository;
import com.studyplatform.study.repository.GoogleDriveConnectionRepository;
import com.studyplatform.study.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Erases what a deleted account kept privately in the study module.
 *
 * <p>The Google Drive connection first: it holds tokens to the person's own Drive, and
 * an account that no longer exists must not keep a key to it. Then private notes and
 * private documents, files included — free text and uploads are where personal details
 * end up. Anything shared with a group stays: it belongs to the group as well.
 *
 * <p>After commit, because a deleted file cannot be put back if the deletion is
 * refused. In its own transaction, as with the invite listener, so a failure here
 * cannot undo a deletion that has already succeeded.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountDeletionStudyListener {

    private final GoogleDriveConnectionRepository drive;
    private final NoteRepository notes;
    private final DocumentRepository documents;
    private final StorageService storage;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAccountDeleted(AccountDeletedEvent event) {
        drive.deleteByUserId(event.userId());

        List<Note> privateNotes = notes.findByAuthorIdAndDeletedFalseOrderByUpdatedAtDesc(event.userId())
                .stream().filter(n -> !n.isSharedWithGroup()).toList();
        notes.deleteAll(privateNotes);

        List<Document> privateDocs =
                documents.findByUploadedByIdAndGroupIdIsNullOrderByUploadedAtDesc(event.userId());
        for (Document d : privateDocs) {
            try {
                storage.delete(d.getStorageKey());
            } catch (Exception e) {
                log.warn("Could not delete stored file {}: {}", d.getStorageKey(), e.getMessage());
            }
        }
        documents.deleteAll(privateDocs);

        log.info("Erased study data of deleted account {}: {} notes, {} documents",
                event.userId(), privateNotes.size(), privateDocs.size());
    }
}
