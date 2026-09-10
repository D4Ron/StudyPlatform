package com.studyplatform.study.dto.stats;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * How a student's study time was actually spent, day by day.
 *
 * <p>{@code days} always covers the whole window including days with nothing in them.
 * Sending only the days that have sessions would let a client draw four bars in a row
 * and make a sporadic fortnight look like a habit — the empty days are the honest part
 * of the picture.
 */
@Data
@Builder
public class ActivityResponse {

    /** One entry per day in the window, oldest first, gaps included as zeros. */
    private List<DayActivity> days;

    private int totalMinutes;

    /** Days in the window with at least one completed session. */
    private int activeDays;

    /**
     * Average over <em>active</em> days, not over the window.
     *
     * <p>Dividing by the window would report a smaller number every day someone rests,
     * which reads as getting worse at studying rather than as having taken a day off.
     */
    private int averageMinutesPerActiveDay;

    /** Minutes per activity label, for a breakdown. Empty when nothing is labelled. */
    private Map<String, Integer> byActivity;

    /** The best day in the window, or null when nothing was studied at all. */
    private DayActivity bestDay;

    @Data
    @Builder
    public static class DayActivity {
        /** ISO date in the student's own zone — see {@code StudyDay}. */
        private String date;
        private int minutes;
        private int sessions;
    }
}
