package com.studyplatform.gamification.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.gamification.entity.XpLog;
import com.studyplatform.gamification.repository.XpLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class XpService {

    private final XpLogRepository xpLogRepository;

    // XP amounts per activity
    public static final int XP_GUIDE_COMPLETED = 50;
    public static final int XP_QUIZ_COMPLETED = 30;
    public static final int XP_QUIZ_PERFECT = 20;  // bonus
    public static final int XP_EXPLANATION_VIEWED = 10;
    public static final int XP_DOCUMENT_UPLOADED = 5;

    // Previously hard-coded at the competition call site, which put reward policy in a
    // feature that has no business setting it.
    public static final int XP_COMPETITION_COMPLETED = 40;
    public static final int XP_COMPETITION_PERFECT = 20;  // bonus

    @Transactional
    public void awardXp(User user, UUID topicId, String topicName,
                        int amount, String source, String sourceId) {

        XpLog xpLog = XpLog.builder()
                .user(user)
                .topicId(topicId)
                .topicName(topicName)
                .xpEarned(amount)
                .source(source)
                .sourceId(sourceId)
                .build();

        xpLogRepository.save(xpLog);
        log.info("Awarded {} XP to user {} for {} ({})",
                amount, user.getEmail(), source, sourceId);
    }

    public int getTotalXp(UUID userId) {
        return xpLogRepository.getTotalXpByUserId(userId);
    }
}
