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
}
