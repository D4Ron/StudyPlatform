package com.studyplatform.gamification.repository;

import com.studyplatform.gamification.entity.XpLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface XpLogRepository extends JpaRepository<XpLog, UUID> {

    @Query("SELECT COALESCE(SUM(x.xpEarned), 0) FROM XpLog x WHERE x.user.id = :userId")
    int getTotalXpByUserId(UUID userId);

    /**
     * Groups on the recorded name rather than joining topics — the ledger is the record
     * of what happened, and it no longer knows how to reach study's tables.
     */
    @Query("SELECT x.topicName, SUM(x.xpEarned) FROM XpLog x "
            + "WHERE x.user.id = :userId AND x.topicName IS NOT NULL "
            + "GROUP BY x.topicName ORDER BY SUM(x.xpEarned) DESC")
    List<Object[]> getXpByTopicForUser(UUID userId);

    List<XpLog> findByUserIdOrderByEarnedAtDesc(UUID userId);
}
