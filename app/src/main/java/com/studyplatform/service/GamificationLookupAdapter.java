package com.studyplatform.service;

import com.studyplatform.core.spi.GamificationLookup;
import com.studyplatform.repository.XpLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Gamification's implementation of its own published surface.
 *
 * <p>Delegates rather than adding methods to {@link BadgeService} or {@link XpService}:
 * those serve gamification's own endpoints, while this answers other modules in terms
 * the kernel defines. Keeping them apart makes it clear which methods are contract.
 */
@Service
@RequiredArgsConstructor
public class GamificationLookupAdapter implements GamificationLookup {

    private final BadgeService badgeService;
    private final XpLogRepository xpLogRepository;

    @Override
    public int levelFor(UUID userId) {
        return badgeService.getLevel(userId).getLevel();
    }

    @Override
    public int totalXpFor(UUID userId) {
        return xpLogRepository.getTotalXpByUserId(userId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<XpAward> recentActivityFor(UUID userId, int limit) {
        return xpLogRepository.findByUserIdOrderByEarnedAtDesc(userId).stream()
                .limit(limit)
                .map(xp -> new XpAward(
                        xp.getSource(),
                        xp.getTopic() != null ? xp.getTopic().getName() : null,
                        xp.getXpEarned(),
                        xp.getEarnedAt()))
                .toList();
    }

    /** Maps the projection's {@code Object[]} rows into typed records at the boundary. */
    @Override
    public List<TopicXp> xpByTopicFor(UUID userId) {
        return xpLogRepository.getXpByTopicForUser(userId).stream()
                .map(row -> new TopicXp((String) row[0], ((Number) row[1]).longValue()))
                .toList();
    }
}
