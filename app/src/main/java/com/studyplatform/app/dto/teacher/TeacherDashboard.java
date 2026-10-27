package com.studyplatform.app.dto.teacher;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Everything the teacher dashboard shows, across every group the teacher belongs to.
 *
 * <p>Mirrors {@code TeacherDashboard} in {@code core/models/teacher.models.ts}. The web
 * dashboard requested this shape from {@code /api/teacher/overview} and the endpoint
 * did not exist, so the page rendered empty for every teacher.
 */
@Data
@Builder
public class TeacherDashboard {
    private int totalGroups;
    /** Distinct students — one who belongs to two of the teacher's groups counts once. */
    private int totalStudents;
    private int totalXp;
    /** Null when no student has taken a quiz yet, rather than a misleading 0%. */
    private Double averageQuizScore;
    private int strugglingCount;
    private int inactiveCount;
    private int activeCount;
    private int totalQuizzesTaken;
    private int totalGuidesCompleted;
    private List<GroupOverview> groups;
    private List<StudentOverview> students;
}
