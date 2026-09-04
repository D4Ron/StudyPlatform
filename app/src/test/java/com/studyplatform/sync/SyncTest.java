package com.studyplatform.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.sync.*;
import com.studyplatform.study.repository.NoteRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The guarantees an offline client is built on. Each of these failing produces a bug
 * that only shows up on a bad connection, which is exactly where it is hardest to
 * diagnose.
 */
class SyncTest extends AbstractIntegrationTest {

    @Autowired private SyncService sync;
    @Autowired private UserRepository userRepository;
    @Autowired private NoteRepository noteRepository;
    @Autowired private ObjectMapper objectMapper;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = save("owner");
    }

    private User save(String prefix) {
        return userRepository.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName(prefix)
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private ObjectNode notePayload(String title, String content) {
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("title", title);
        payload.put("content", content);
        payload.put("sharedWithGroup", false);
        return payload;
    }

    private SyncOperation create(UUID operationId, UUID noteId, String title) {
        return new SyncOperation(operationId, "note", noteId,
                SyncOperation.Type.CREATE, notePayload(title, "written offline"),
                Instant.now());
    }

    // ── Retries ───────────────────────────────────────────────

    @Test
    @DisplayName("re-uploading a batch does not duplicate its records")
    void retriesAreFree() {
        UUID operationId = UUID.randomUUID();
        UUID noteId = UUID.randomUUID();

        List<SyncResult> first = sync.push(owner, List.of(create(operationId, noteId, "Notes")));
        assertThat(first.get(0).status()).isEqualTo(SyncResult.Status.APPLIED);

        // The phone never saw the reply and sends the same batch again.
        List<SyncResult> second = sync.push(owner, List.of(create(operationId, noteId, "Notes")));

        assertThat(second.get(0).status())
                .as("a lost reply must not cost the user a duplicate note")
                .isEqualTo(SyncResult.Status.DUPLICATE);
        assertThat(noteRepository.findByAuthorIdAndDeletedFalseOrderByUpdatedAtDesc(
                owner.getId())).hasSize(1);
    }

    @Test
    @DisplayName("the client's id becomes the record's id")
    void clientAssignsTheIdentity() {
        UUID noteId = UUID.randomUUID();

        sync.push(owner, List.of(create(UUID.randomUUID(), noteId, "Chimie")));

        assertThat(noteRepository.findById(noteId))
                .as("a record created offline keeps the identity it already had")
                .isPresent();
    }

    // ── Partial failure ───────────────────────────────────────

    @Test
    @DisplayName("one bad operation does not sink the batch")
    void oneFailureDoesNotStrandTheRest() {
        UUID goodNote = UUID.randomUUID();

        List<SyncResult> results = sync.push(owner, List.of(
                create(UUID.randomUUID(), goodNote, "Bonne note"),
                // A record type this server has never heard of.
                new SyncOperation(UUID.randomUUID(), "unknown-type", UUID.randomUUID(),
                        SyncOperation.Type.CREATE, notePayload("x", "y"), Instant.now()),
                create(UUID.randomUUID(), UUID.randomUUID(), "Autre note")));

        assertThat(results).hasSize(3);
        assertThat(results.get(0).status()).isEqualTo(SyncResult.Status.APPLIED);
        assertThat(results.get(1).status()).isEqualTo(SyncResult.Status.REJECTED);
        assertThat(results.get(2).status())
                .as("a week of offline changes must not be lost to one bad row")
                .isEqualTo(SyncResult.Status.APPLIED);
    }

    // ── Ownership ─────────────────────────────────────────────

    @Test
    @DisplayName("a client cannot overwrite someone else's record")
    void ownershipIsCheckedAgainstTheStoredRow() {
        UUID noteId = UUID.randomUUID();
        sync.push(owner, List.of(create(UUID.randomUUID(), noteId, "Privé")));

        User attacker = save("attacker");

        List<SyncResult> results = sync.push(attacker, List.of(
                new SyncOperation(UUID.randomUUID(), "note", noteId,
                        SyncOperation.Type.UPDATE, notePayload("Volé", "..."), Instant.now())));

        assertThat(results.get(0).status())
                .as("the entity id came from the client and proves nothing")
                .isEqualTo(SyncResult.Status.REJECTED);
        assertThat(noteRepository.findById(noteId).orElseThrow().getTitle())
                .isEqualTo("Privé");
    }

    // ── Deletion ──────────────────────────────────────────────

    @Test
    @DisplayName("a deletion travels as a tombstone, not an absence")
    void deletionsPropagate() {
        UUID noteId = UUID.randomUUID();
        sync.push(owner, List.of(create(UUID.randomUUID(), noteId, "À supprimer")));

        sync.push(owner, List.of(new SyncOperation(UUID.randomUUID(), "note", noteId,
                SyncOperation.Type.DELETE, null, Instant.now())));

        List<SyncRecord> pulled = sync.pull(owner, null, List.of("note"), null).getRecords();

        assertThat(pulled).hasSize(1);
        assertThat(pulled.get(0).deleted())
                .as("without a tombstone another device can never tell 'deleted "
                        + "elsewhere' from 'not downloaded yet'")
                .isTrue();
        assertThat(noteRepository.findByAuthorIdAndDeletedFalseOrderByUpdatedAtDesc(
                owner.getId())).isEmpty();
    }

    // ── Pull ──────────────────────────────────────────────────

    @Test
    @DisplayName("a pull returns only what changed after the cursor")
    void pullIsIncremental() {
        sync.push(owner, List.of(create(UUID.randomUUID(), UUID.randomUUID(), "Ancienne")));

        Instant cursor = Instant.now();

        sync.push(owner, List.of(create(UUID.randomUUID(), UUID.randomUUID(), "Nouvelle")));

        List<SyncRecord> since = sync.pull(owner, cursor, List.of("note"), null).getRecords();

        assertThat(since).hasSize(1);
        assertThat(since.get(0).payload().path("title").asText()).isEqualTo("Nouvelle");
    }

    @Test
    @DisplayName("a first sync with no cursor returns everything")
    void firstSyncReturnsEverything() {
        sync.push(owner, List.of(
                create(UUID.randomUUID(), UUID.randomUUID(), "Une"),
                create(UUID.randomUUID(), UUID.randomUUID(), "Deux")));

        assertThat(sync.pull(owner, null, List.of("note"), null).getRecords()).hasSize(2);
    }

    @Test
    @DisplayName("a pull never returns another user's records")
    void pullIsScopedToTheUser() {
        sync.push(owner, List.of(create(UUID.randomUUID(), UUID.randomUUID(), "Mienne")));

        User other = save("other");
        assertThat(sync.pull(other, null, List.of("note"), null).getRecords()).isEmpty();
    }

    // ── Conflicts ─────────────────────────────────────────────

    @Test
    @DisplayName("a stale edit loses to a newer server copy and is told so")
    void staleEditsConflict() {
        UUID noteId = UUID.randomUUID();
        sync.push(owner, List.of(create(UUID.randomUUID(), noteId, "Original")));

        // A device that has been offline since before the note existed.
        Instant longAgo = Instant.now().minusSeconds(3600);

        List<SyncResult> results = sync.push(owner, List.of(
                new SyncOperation(UUID.randomUUID(), "note", noteId,
                        SyncOperation.Type.UPDATE, notePayload("Périmé", "..."), longAgo)));

        assertThat(results.get(0).status()).isEqualTo(SyncResult.Status.CONFLICT);
        assertThat(results.get(0).record().payload().path("title").asText())
                .as("the client is handed the version that won, so the user can see it")
                .isEqualTo("Original");
    }
}
