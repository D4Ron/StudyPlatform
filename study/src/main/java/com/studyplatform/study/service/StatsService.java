package com.studyplatform.study.service;

import com.studyplatform.study.dto.stats.DashboardStatsResponse;
import com.studyplatform.study.dto.stats.StudySessionRequest;
import com.studyplatform.study.entity.StudySession;
import com.studyplatform.study.entity.Topic;
import com.studyplatform.core.spi.QuizAttemptLookup;
import com.studyplatform.core.spi.GamificationLookup;
import com.studyplatform.core.spi.StudyGuideLookup;
import com.studyplatform.core.entity.User;
import com.studyplatform.study.repository.*;
import com.studyplatform.core.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StatsService {

    private final StudyGuideLookup studyGuides;
    private final GamificationLookup gamification;
    private final QuizAttemptLookup quizAttempts;
    private final StudySessionRepository sessionRepository;
    private final TopicRepository topicRepository;

    public DashboardStatsResponse getDashboardStats(UUID userId) {
        int totalXp = gamification.totalXpFor(userId);
        long totalSeconds = sessionRepository.getTotalStudySecondsForUser(userId);
        long guidesCount = studyGuides.countForUser(userId);
        long quizzesCount = quizAttempts.countForUser(userId);
        Double avgScore = quizAttempts.averageScoreForUser(userId);

        List<DashboardStatsResponse.TopicXp> xpByTopic = gamification.xpByTopicFor(userId)
                .stream()
                .map(row -> DashboardStatsResponse.TopicXp.builder()
                        .topic(row.topic())
                        .xp(row.xp())
                        .build())
                .toList();

        List<DashboardStatsResponse.RecentActivity> recent = gamification
                .recentActivityFor(userId, 10)
                .stream()
                .map(award -> DashboardStatsResponse.RecentActivity.builder()
                        .type(award.source())
                        .description(award.source()
                                + (award.topicName() != null ? " — " + award.topicName() : ""))
                        .xpEarned(award.xp())
                        .timestamp(award.earnedAt().toString())
                        .build())
                .toList();

        return DashboardStatsResponse.builder()
                .totalXp(totalXp)
                .totalStudyMinutes(totalSeconds / 60)
                .guidesCompleted((int) guidesCount)
                .quizzesTaken((int) quizzesCount)
                .averageQuizScore(avgScore != null ? Math.round(avgScore * 10.0) / 10.0 : null)
                .xpByTopic(xpByTopic)
                .recentActivity(recent)
                .build();
    }

    @Transactional
    public void logSession(User user, StudySessionRequest request) {
        Topic topic = null;
        if (request.getTopicId() != null) {
            // Only the student's own, live topic. A session is still worth logging if
            // the topic is not, so an unusable one is dropped rather than refused.
            topic = topicRepository.findById(request.getTopicId())
                    .filter(t -> !t.isDeleted())
                    .filter(t -> t.getUser().getId().equals(user.getId()))
                    .orElse(null);
        }

        StudySession session = StudySession.builder()
                .user(user)
                .topic(topic)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .focusScore(request.getFocusScore())
                .activity(request.getActivity())
                .build();

        sessionRepository.save(session);
        log.info("Study session logged for user {}", user.getEmail());
    }
}
