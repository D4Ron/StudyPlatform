package com.studyplatform.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.study.dto.stats.StreakResponse;
import com.studyplatform.study.entity.StudySession;
import com.studyplatform.study.repository.StudySessionRepository;
import com.studyplatform.study.service.StreakService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Streak arithmetic, which is mostly about the edges.
 *
 * <p>The interesting cases are all ones a naive implementation gets wrong: the morning
 * before you have studied, several sessions in one evening, and a gap that should end
 * the run but not erase the record of it.
 */
class StreakTest extends AbstractIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Africa/Lome");

    @Autowired StreakService streakService;
    @Autowired StudySessionRepository sessionRepository;
    @Autowired UserRepository userRepository;

    private User student;

    @BeforeEach
    void setUp() {
        student = userRepository.save(User.builder()
                .email("streak-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Afi").lastName("Sena")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    /** A session at midday on the given day, in the zone streaks are counted in. */
    private void sessionOn(LocalDate day) {
        Instant start = day.atTime(LocalTime.NOON).atZone(ZONE).toInstant();
        sessionRepository.save(StudySession.builder()
                .user(student)
                .startTime(start)
                .endTime(start.plusSeconds(1500))
                .focusScore(100)
                .activity("TEST")
                .build());
    }

    @Test
    @DisplayName("no sessions is a streak of zero, not an error")
    void noSessions() {
        StreakResponse streak = streakService.forUser(student.getId());

        assertThat(streak.getCurrentStreak()).isZero();
        assertThat(streak.getLongestStreak()).isZero();
        assertThat(streak.getDaysStudied()).isZero();
        assertThat(streak.isStudiedToday()).isFalse();
        assertThat(streak.getLastStudiedOn()).isNull();
    }

    @Test
    @DisplayName("three consecutive days ending today counts three")
    void consecutiveDaysEndingToday() {
        LocalDate today = LocalDate.now(ZONE);
        sessionOn(today.minusDays(2));
        sessionOn(today.minusDays(1));
        sessionOn(today);

        StreakResponse streak = streakService.forUser(student.getId());

        assertThat(streak.getCurrentStreak()).isEqualTo(3);
        assertThat(streak.isStudiedToday()).isTrue();
    }

    @Test
    @DisplayName("a run ending yesterday is still alive — the morning must not break it")
    void runEndingYesterdayIsAlive() {
        LocalDate today = LocalDate.now(ZONE);
        sessionOn(today.minusDays(2));
        sessionOn(today.minusDays(1));

        StreakResponse streak = streakService.forUser(student.getId());

        // This is the case that matters: at 9am, before today's session, a streak of 2
        // must not read as 0 — that tells someone yesterday's work was wasted.
        assertThat(streak.getCurrentStreak()).isEqualTo(2);
        assertThat(streak.isStudiedToday()).isFalse();
    }

    @Test
    @DisplayName("a full day missed ends the run")
    void gapEndsTheRun() {
        LocalDate today = LocalDate.now(ZONE);
        sessionOn(today.minusDays(5));
        sessionOn(today.minusDays(4));
        sessionOn(today.minusDays(3));

        StreakResponse streak = streakService.forUser(student.getId());

        assertThat(streak.getCurrentStreak()).isZero();
        // But the record of it survives, which is what makes rebuilding worth doing.
        assertThat(streak.getLongestStreak()).isEqualTo(3);
    }

    @Test
    @DisplayName("several sessions in one evening are one day, not several")
    void multipleSessionsSameDayCountOnce() {
        LocalDate today = LocalDate.now(ZONE);
        sessionOn(today);
        sessionOn(today);
        sessionOn(today);

        StreakResponse streak = streakService.forUser(student.getId());

        // Counting sessions would reward fragmenting study rather than doing it.
        assertThat(streak.getCurrentStreak()).isEqualTo(1);
        assertThat(streak.getDaysStudied()).isEqualTo(1);
    }

    @Test
    @DisplayName("the longest run is remembered even when an older one was longer")
    void longestIsTheBestEver() {
        LocalDate today = LocalDate.now(ZONE);
        for (int i = 20; i >= 16; i--) {
            sessionOn(today.minusDays(i));
        }
        sessionOn(today);

        StreakResponse streak = streakService.forUser(student.getId());

        assertThat(streak.getCurrentStreak()).isEqualTo(1);
        assertThat(streak.getLongestStreak()).isEqualTo(5);
    }
}
