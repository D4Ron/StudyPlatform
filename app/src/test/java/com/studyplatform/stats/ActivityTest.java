package com.studyplatform.stats;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.study.dto.stats.ActivityResponse;
import com.studyplatform.study.entity.StudySession;
import com.studyplatform.study.repository.StudySessionRepository;
import com.studyplatform.study.service.ActivityService;
import com.studyplatform.study.service.StudyDay;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The activity chart.
 *
 * <p>Most of these guard against a chart that is wrong in a way nobody would notice:
 * a missing empty day makes a sporadic fortnight look like a habit, and one session the
 * app failed to close can otherwise dwarf every real one on it.
 */
class ActivityTest extends AbstractIntegrationTest {

    @Autowired private ActivityService activityService;
    @Autowired private UserRepository userRepository;
    @Autowired private StudySessionRepository sessionRepository;

    private User user;

    @BeforeEach
    void setUp() {
        user = userRepository.save(User.builder()
                .email("activity-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName("Activity")
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    /** A session on {@code day}, starting mid-morning so it cannot drift across midnight. */
    private void session(LocalDate day, int minutes, String activity) {
        Instant start = day.atTime(LocalTime.of(10, 0)).atZone(StudyDay.ZONE).toInstant();
        sessionRepository.save(StudySession.builder()
                .user(user)
                .startTime(start)
                .endTime(start.plus(Duration.ofMinutes(minutes)))
                .activity(activity)
                .deleted(false)
                .updatedAt(Instant.now())
                .build());
    }

    @Test
    @DisplayName("the window covers every day, including the empty ones")
    void windowIncludesEmptyDays() {
        session(StudyDay.today(), 30, "POMODORO");

        ActivityResponse activity = activityService.forUser(user.getId(), 7);

        assertThat(activity.getDays()).hasSize(7);
        assertThat(activity.getDays().get(6).getDate()).isEqualTo(StudyDay.today().toString());
        assertThat(activity.getDays().stream().filter(d -> d.getMinutes() == 0)).hasSize(6);
    }

    @Test
    @DisplayName("days are oldest first, so a chart reads left to right")
    void daysAreChronological() {
        ActivityResponse activity = activityService.forUser(user.getId(), 5);

        assertThat(activity.getDays()).extracting(ActivityResponse.DayActivity::getDate)
                .isSorted();
    }

    @Test
    @DisplayName("minutes on the same day are summed, and sessions counted")
    void sameDayAccumulates() {
        LocalDate today = StudyDay.today();
        session(today, 25, "POMODORO");
        session(today, 35, "POMODORO");

        ActivityResponse activity = activityService.forUser(user.getId(), 7);
        ActivityResponse.DayActivity todayEntry = activity.getDays().get(6);

        assertThat(todayEntry.getMinutes()).isEqualTo(60);
        assertThat(todayEntry.getSessions()).isEqualTo(2);
        assertThat(activity.getTotalMinutes()).isEqualTo(60);
    }

    @Test
    @DisplayName("a session the app never closed cannot dwarf the real ones")
    void runawaySessionIsCapped() {
        LocalDate today = StudyDay.today();
        // Three days of wall-clock time on one row — a timer left running.
        session(today, 60 * 24 * 3, "POMODORO");

        ActivityResponse activity = activityService.forUser(user.getId(), 7);

        assertThat(activity.getTotalMinutes())
                .as("capped at six hours rather than counting three days")
                .isEqualTo(6 * 60);
    }

    @Test
    @DisplayName("an unfinished session contributes nothing")
    void openSessionIsNotCounted() {
        sessionRepository.save(StudySession.builder()
                .user(user)
                .startTime(Instant.now().minus(Duration.ofMinutes(20)))
                .endTime(null)
                .deleted(false)
                .updatedAt(Instant.now())
                .build());

        ActivityResponse activity = activityService.forUser(user.getId(), 7);

        assertThat(activity.getTotalMinutes()).isZero();
        assertThat(activity.getActiveDays()).isZero();
    }

    @Test
    @DisplayName("a deleted session stops counting towards the totals")
    void tombstonesAreExcluded() {
        session(StudyDay.today(), 45, "POMODORO");
        StudySession only = sessionRepository
                .findByUserIdAndDeletedFalseOrderByStartTimeDesc(user.getId()).get(0);
        only.setDeleted(true);
        sessionRepository.save(only);

        assertThat(activityService.forUser(user.getId(), 7).getTotalMinutes()).isZero();
    }

    @Test
    @DisplayName("the average is over active days, not over the window")
    void averageIgnoresRestDays() {
        LocalDate today = StudyDay.today();
        session(today, 60, "POMODORO");
        session(today.minusDays(1), 20, "POMODORO");

        ActivityResponse activity = activityService.forUser(user.getId(), 30);

        assertThat(activity.getActiveDays()).isEqualTo(2);
        // 80 over two active days, not over thirty — a rest day is not a worse average.
        assertThat(activity.getAverageMinutesPerActiveDay()).isEqualTo(40);
    }

    @Test
    @DisplayName("minutes are broken down by activity label")
    void breaksDownByActivity() {
        LocalDate today = StudyDay.today();
        session(today, 25, "POMODORO");
        session(today, 15, "READING");

        ActivityResponse activity = activityService.forUser(user.getId(), 7);

        assertThat(activity.getByActivity())
                .containsEntry("POMODORO", 25)
                .containsEntry("READING", 15);
    }

    @Test
    @DisplayName("the best day is the busiest one in the window")
    void bestDayIsTheBusiest() {
        LocalDate today = StudyDay.today();
        session(today.minusDays(2), 90, "POMODORO");
        session(today, 20, "POMODORO");

        ActivityResponse activity = activityService.forUser(user.getId(), 7);

        assertThat(activity.getBestDay()).isNotNull();
        assertThat(activity.getBestDay().getDate()).isEqualTo(today.minusDays(2).toString());
        assertThat(activity.getBestDay().getMinutes()).isEqualTo(90);
    }

    @Test
    @DisplayName("someone who has never studied gets an empty window, not an error")
    void emptyHistoryIsFine() {
        ActivityResponse activity = activityService.forUser(user.getId(), 14);

        assertThat(activity.getDays()).hasSize(14);
        assertThat(activity.getTotalMinutes()).isZero();
        assertThat(activity.getAverageMinutesPerActiveDay()).isZero();
        assertThat(activity.getBestDay()).isNull();
        assertThat(activity.getByActivity()).isEmpty();
    }

    @Test
    @DisplayName("an absurd window is clamped rather than refused")
    void windowIsClamped() {
        assertThat(activityService.forUser(user.getId(), 100_000).getDays())
                .hasSize(ActivityService.MAX_DAYS);
        assertThat(activityService.forUser(user.getId(), 0).getDays()).hasSize(1);
        assertThat(activityService.forUser(user.getId(), -5).getDays()).hasSize(1);
    }

    @Test
    @DisplayName("another user's sessions are not in the chart")
    void scopedToTheUser() {
        User other = userRepository.save(User.builder()
                .email("other-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Other").lastName("Person")
                .accountType(AccountType.STUDENT).emailVerified(true).build());

        session(StudyDay.today(), 50, "POMODORO");

        assertThat(activityService.forUser(other.getId(), 7).getTotalMinutes()).isZero();
    }
}
