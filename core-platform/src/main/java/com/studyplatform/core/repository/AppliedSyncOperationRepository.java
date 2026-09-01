package com.studyplatform.core.repository;

import com.studyplatform.core.entity.AppliedSyncOperation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface AppliedSyncOperationRepository
        extends JpaRepository<AppliedSyncOperation, UUID> {

    /**
     * Operation ids are only useful for as long as a client might retry them. Keeping
     * them forever would grow a table nobody reads.
     */
    @Modifying
    @Query("DELETE FROM AppliedSyncOperation o WHERE o.appliedAt < :cutoff")
    int deleteAppliedBefore(@Param("cutoff") Instant cutoff);
}
