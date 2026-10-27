package com.studyplatform.app.dto.teacher;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.UUID;

@Data
@Builder(toBuilder = true)
public class StudentOverview {
    private UUID userId;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private int totalXp;
    private int level;
    private int guidesCompleted;
    private int quizzesTaken;
    private Double averageQuizScore;
    private String status;
    /** Set on the cross-group overview, where one student can sit in several. */
    private List<String> groupNames;
}
