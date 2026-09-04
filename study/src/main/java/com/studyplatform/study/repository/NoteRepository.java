package com.studyplatform.study.repository;

import com.studyplatform.study.entity.Note;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface NoteRepository extends JpaRepository<Note, UUID> {

    /** Deleted notes are tombstones — never shown, only synced. */
    List<Note> findByAuthorIdAndDeletedFalseOrderByUpdatedAtDesc(UUID authorId);

    List<Note> findByGroupIdAndSharedWithGroupTrueAndDeletedFalseOrderByUpdatedAtDesc(
            UUID groupId);

    /**
     * Everything the author has touched, tombstones included — a client that missed a
     * deletion would keep the note forever. Used for a first sync.
     *
     * <p>Two methods rather than one with {@code :since IS NULL}: PostgreSQL cannot
     * infer the type of a null bind parameter in that comparison and rejects the query
     * outright.
     */
    List<Note> findByAuthorIdOrderByUpdatedAtAsc(UUID authorId, Pageable pageable);

    /** The same, restricted to what changed after a cursor. */
    List<Note> findByAuthorIdAndUpdatedAtAfterOrderByUpdatedAtAsc(
            UUID authorId, Instant since, Pageable pageable);
}
