package com.studyplatform.study.dto.stats;

import lombok.Builder;
import lombok.Data;

/**
 * A student's study streak.
 *
 * <p>{@code studiedToday} is sent separately from {@code currentStreak} on purpose: a
 * streak of 4 means something different at 9am with nothing logged yet (keep it alive
 * today) than it does at 9pm having already studied (it is safe). The clients need to
 * tell those apart to say anything useful, and cannot derive it from the count alone.
 */
@Data
@Builder
public class StreakResponse {
    private int currentStreak;
    private int longestStreak;
    /** Distinct days with at least one session, ever. */
    private int daysStudied;
    private boolean studiedToday;
    /** ISO date, or null for someone who has never logged a session. */
    private String lastStudiedOn;
}
