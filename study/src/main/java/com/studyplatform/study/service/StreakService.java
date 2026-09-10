package com.studyplatform.study.service;

import com.studyplatform.study.dto.stats.StreakResponse;
import com.studyplatform.study.entity.StudySession;
import com.studyplatform.study.repository.StudySessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

/**
 * How many days in a row someone has studied.
 *
 * <p>A streak is the cheapest motivation a study app has, and the easiest to get subtly
 * wrong. Three decisions shape this one:
 *
 * <ul>
 *   <li><b>Today not counting is not a broken streak.</b> A streak that resets at
 *       midnight would tell someone at 9am that yesterday's work was wasted. It stays
 *       alive while the most recent day is today <em>or</em> yesterday, and only breaks
 *       once a full day has passed with nothing in it.</li>
 *   <li><b>Days, not sessions.</b> Five sessions in one evening is one day. Counting
 *       sessions would reward fragmenting your study rather than doing it.</li>
 *   <li><b>The student's own day boundary.</b> Dates come from {@link StudyDay} rather
 *       than UTC — a session at 22:00 in Lomé is that day's work, and UTC would
 *       sometimes file it under tomorrow. The activity chart uses the same zone, so the
 *       two can never disagree about which day a session belongs to.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class StreakService {

    private final StudySessionRepository sessionRepository;

    @Transactional(readOnly = true)
    public StreakResponse forUser(UUID userId) {
        List<StudySession> sessions =
                sessionRepository.findByUserIdAndDeletedFalseOrderByStartTimeDesc(userId);

        SortedSet<LocalDate> days = new TreeSet<>();
        for (StudySession session : sessions) {
            Instant start = session.getStartTime();
            if (start != null) {
                days.add(StudyDay.of(start));
            }
        }

        LocalDate today = StudyDay.today();

        return StreakResponse.builder()
                .currentStreak(currentStreak(days, today))
                .longestStreak(longestStreak(days))
                .daysStudied(days.size())
                .studiedToday(days.contains(today))
                .lastStudiedOn(days.isEmpty() ? null : days.last().toString())
                .build();
    }

    /**
     * The run ending today or yesterday.
     *
     * <p>Anchoring on yesterday when today is empty is what stops the streak from
     * appearing broken for the whole morning before someone has sat down to study.
     */
    private int currentStreak(SortedSet<LocalDate> days, LocalDate today) {
        if (days.isEmpty()) {
            return 0;
        }

        LocalDate anchor;
        if (days.contains(today)) {
            anchor = today;
        } else if (days.contains(today.minusDays(1))) {
            anchor = today.minusDays(1);
        } else {
            return 0;
        }

        int streak = 0;
        LocalDate cursor = anchor;
        while (days.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    /** The longest run ever, which is what makes a broken streak worth rebuilding. */
    private int longestStreak(SortedSet<LocalDate> days) {
        int best = 0;
        int run = 0;
        LocalDate previous = null;

        for (LocalDate day : days) {
            run = (previous != null && ChronoUnit.DAYS.between(previous, day) == 1)
                    ? run + 1
                    : 1;
            best = Math.max(best, run);
            previous = day;
        }
        return best;
    }
}
