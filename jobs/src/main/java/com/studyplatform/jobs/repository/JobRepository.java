package com.studyplatform.jobs.repository;

import com.studyplatform.jobs.entity.Job;
import com.studyplatform.jobs.enums.JobStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    @Query("SELECT j FROM Job j WHERE j.user.id = :userId ORDER BY j.createdAt DESC")
    List<Job> findRecent(@Param("userId") UUID userId, Pageable pageable);

    /**
     * Marks jobs that were still running when the process died. Without this, a
     * restart mid-generation leaves a job spinning in the tray forever.
     */
    @Modifying
    @Query("UPDATE Job j SET j.status = :failed, j.errorMessage = :message, "
            + "j.completedAt = :now WHERE j.status IN (:active)")
    int failInterrupted(@Param("failed") JobStatus failed,
                        @Param("active") List<JobStatus> active,
                        @Param("message") String message,
                        @Param("now") Instant now);

    @Modifying
    @Query("DELETE FROM Job j WHERE j.completedAt IS NOT NULL AND j.completedAt < :cutoff")
    int deleteFinishedBefore(@Param("cutoff") Instant cutoff);

    /**
     * How much AI work this user has asked for since a cutoff.
     *
     * <p>Derived from the jobs that were actually created rather than from a separate
     * counter. A parallel counter drifts - it resets on redeploy, misses whatever was
     * submitted while it was down, and has to be kept in step with the thing it counts.
     * This cannot disagree with reality because it *is* reality.
     *
     * <p>Failed jobs count. The model was called and the tokens were spent whether or
     * not the answer parsed, and a guard that only counts successes can be defeated by
     * asking for something that always fails.
     */
    @Query("SELECT COUNT(j) FROM Job j WHERE j.user.id = :userId AND j.createdAt >= :since")
    long countSince(@Param("userId") UUID userId, @Param("since") Instant since);
}
