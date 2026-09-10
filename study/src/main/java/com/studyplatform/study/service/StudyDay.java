package com.studyplatform.study.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Where a moment in time falls on a student's calendar.
 *
 * <p>Shared by the streak and the activity chart because the two must agree. If one
 * counted days in UTC and the other in local time, a session at 22:00 would land on
 * different days in each, and the chart would contradict the streak for anyone studying
 * in the evening — which is most of them.
 */
public final class StudyDay {

    /**
     * The zone days are counted in.
     *
     * <p>Africa/Lome is UTC+0 all year with no daylight saving, which makes "the
     * student's day" unambiguous for the audience this is built for. A per-user timezone
     * is the right answer once there are users outside it; this is a deliberate
     * placeholder, not an assumption that everyone lives here.
     */
    public static final ZoneId ZONE = ZoneId.of("Africa/Lome");

    private StudyDay() {
    }

    public static LocalDate of(Instant instant) {
        return LocalDate.ofInstant(instant, ZONE);
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
