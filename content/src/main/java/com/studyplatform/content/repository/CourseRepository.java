package com.studyplatform.content.repository;

import com.studyplatform.content.entity.Course;
import com.studyplatform.content.enums.CourseStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every query filters {@code deleted = false} — soft-deleted courses must never surface,
 * publicly or to their author.
 */
public interface CourseRepository extends JpaRepository<Course, UUID> {

    // Every query fetch-joins the author. Responses carry the author's name, and the
    // mapping happens outside a transaction, so a lazy proxy would throw
    // LazyInitializationException — including on the unauthenticated public catalog.

    @Query("SELECT c FROM Course c JOIN FETCH c.author "
            + "WHERE c.author.id = :authorId AND c.deleted = false "
            + "ORDER BY c.updatedAt DESC")
    List<Course> findByAuthor(@Param("authorId") UUID authorId);

    @Query("SELECT c FROM Course c JOIN FETCH c.author WHERE c.id = :id AND c.deleted = false")
    Optional<Course> findActiveById(@Param("id") UUID id);

    @Query("SELECT c FROM Course c JOIN FETCH c.author "
            + "WHERE c.slug = :slug AND c.status = :status AND c.deleted = false")
    Optional<Course> findBySlugAndStatus(@Param("slug") String slug,
                                         @Param("status") CourseStatus status);

    @Query("SELECT c FROM Course c JOIN FETCH c.author "
            + "WHERE c.status = :status AND c.deleted = false "
            + "AND (:domain IS NULL OR c.domain = :domain) "
            + "ORDER BY c.publishedAt DESC")
    List<Course> findPublished(@Param("status") CourseStatus status,
                               @Param("domain") String domain,
                               Pageable pageable);

    boolean existsBySlug(String slug);

    /**
     * Finds by slug regardless of status or tombstone - the seeder needs to recognise
     * its own rows even when they are drafts or were soft-deleted, so that re-running
     * refreshes rather than creating a duplicate slug.
     */
    @Query("SELECT c FROM Course c JOIN FETCH c.author WHERE c.slug = :slug")
    Optional<Course> findBySlugIncludingDrafts(@Param("slug") String slug);

    /**
     * Incremented directly rather than through the entity so a public read does not
     * bump {@code version}/{@code updatedAt} and race with the author's own edits.
     */
    @Modifying
    @Query("UPDATE Course c SET c.viewCount = c.viewCount + 1 WHERE c.id = :id")
    void incrementViewCount(@Param("id") UUID id);
}
