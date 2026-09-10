package com.studyplatform.study.service;

import com.studyplatform.study.dto.stats.ActivityResponse;
import com.studyplatform.study.entity.StudySession;
import com.studyplatform.study.repository.StudySessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * What a student's study time actually looks like over the last few weeks.
 *
 * <p>The streak answers "am I keeping it up"; this answers "where did the time go", which
 * is the question worth asking once the streak is established.
 */
@Service
@RequiredArgsConstructor
public class ActivityService {

    /** Default window. Long enough to show a pattern, short enough to read on a phone. */
    public static final int DEFAULT_DAYS = 30;

    /** Widest window offered. Past this the daily bars are too thin to mean anything. */
    public static final int MAX_DAYS = 180;

    /**
     * The longest a single session may contribute.
     *
     * <p>A session is opened when studying starts and closed when it ends, so one the
     * app failed to close — killed mid-session, or a timer left running overnight — can
     * carry a duration of days. Left uncapped, one such row buries every real session on
     * the chart and inflates the total beyond anything the student did. Six hours is
     * past any plausible unbroken sitting, so capping there loses nothing real and
     * contains the damage from a row that is already wrong.
     */
    private static final Duration MAX_SESSION = Duration.ofHours(6);

    private final StudySessionRepository sessionRepository;

    @Transactional(readOnly = true)
    public ActivityResponse forUser(UUID userId, int requestedDays) {
        int windowDays = Math.min(Math.max(requestedDays, 1), MAX_DAYS);

        LocalDate today = StudyDay.today();
        LocalDate from = today.minusDays(windowDays - 1L);

        // Fetched from the window's start in the student's zone, not "now minus N days":
        // a session at 01:00 today belongs to today even though it is more than N*24h
        // from the far edge of the window.
        Instant since = from.atStartOfDay(StudyDay.ZONE).toInstant();

        List<StudySession> sessions = sessionRepository
                .findByUserIdAndDeletedFalseAndStartTimeAfterOrderByStartTimeDesc(userId, since);

        Map<LocalDate, int[]> perDay = new TreeMap<>();
        Map<String, Integer> perActivity = new LinkedHashMap<>();
        int totalMinutes = 0;

        for (StudySession session : sessions) {
            Instant start = session.getStartTime();
            Instant end = session.getEndTime();

            // An open session has no duration yet. Counting it as zero is right — it is
            // not finished, and guessing at its length would report work not yet done.
            if (start == null || end == null || !end.isAfter(start)) {
                continue;
            }

            LocalDate day = StudyDay.of(start);
            if (day.isBefore(from) || day.isAfter(today)) {
                continue;
            }

            int minutes = (int) Math.min(
                    Duration.between(start, end).toMinutes(), MAX_SESSION.toMinutes());
            if (minutes <= 0) {
                continue;
            }

            int[] cell = perDay.computeIfAbsent(day, d -> new int[2]);
            cell[0] += minutes;
            cell[1] += 1;
            totalMinutes += minutes;

            String activity = session.getActivity();
            if (activity != null && !activity.isBlank()) {
                perActivity.merge(activity, minutes, Integer::sum);
            }
        }

        List<ActivityResponse.DayActivity> days = new ArrayList<>(windowDays);
        ActivityResponse.DayActivity best = null;

        for (LocalDate day = from; !day.isAfter(today); day = day.plusDays(1)) {
            int[] cell = perDay.getOrDefault(day, new int[2]);
            ActivityResponse.DayActivity entry = ActivityResponse.DayActivity.builder()
                    .date(day.toString())
                    .minutes(cell[0])
                    .sessions(cell[1])
                    .build();
            days.add(entry);

            if (entry.getMinutes() > 0
                    && (best == null || entry.getMinutes() > best.getMinutes())) {
                best = entry;
            }
        }

        int activeDays = (int) perDay.values().stream().filter(c -> c[0] > 0).count();

        return ActivityResponse.builder()
                .days(days)
                .totalMinutes(totalMinutes)
                .activeDays(activeDays)
                .averageMinutesPerActiveDay(activeDays == 0 ? 0 : totalMinutes / activeDays)
                .byActivity(perActivity)
                .bestDay(best)
                .build();
    }
}
