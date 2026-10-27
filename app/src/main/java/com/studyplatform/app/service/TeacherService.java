package com.studyplatform.app.service;

import com.studyplatform.app.dto.teacher.GroupOverview;
import com.studyplatform.app.dto.teacher.StudentOverview;
import com.studyplatform.app.dto.teacher.TeacherDashboard;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.spi.GamificationLookup;
import com.studyplatform.core.spi.QuizAttemptLookup;
import com.studyplatform.core.spi.StudyGroupLookup;
import com.studyplatform.core.spi.StudyGuideLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * What a teacher sees of the students in their groups.
 *
 * <p>Two things here were wrong before, and both made the numbers lie.
 *
 * <p>Every member of a group was treated as a student, including the teacher, who
 * therefore appeared in their own class list — usually flagged inactive, since teachers
 * do not take the quizzes. Only {@code STUDENT} accounts are assessed now.
 *
 * <p>And "struggling" had two definitions. Each student's status said STRUGGLING below
 * a 60% quiz average and INACTIVE with no XP and no guides, while the endpoint that
 * listed struggling students used a different rule of its own — so a student could be
 * listed as struggling while their own status read ACTIVE. Both now come from
 * {@link #classify}.
 */
@Service
@RequiredArgsConstructor
public class TeacherService {

    /** Below this quiz average, a student is struggling with the material. */
    static final double STRUGGLING_BELOW = 60.0;

    private final StudyGuideLookup studyGuides;
    private final GamificationLookup gamification;
    private final QuizAttemptLookup quizAttempts;
    private final StudyGroupLookup studyGroups;
    private final UserRepository userRepository;

    public void requireTeacher(User user) {
        if (user.getAccountType() != AccountType.TEACHER) {
            throw ApiException.forbidden("This endpoint is restricted to teachers");
        }
    }

    public List<GroupOverview> getMyGroups(User teacher) {
        requireTeacher(teacher);
        return studyGroups.findForMember(teacher.getId()).stream()
                .map(summary -> buildGroupOverview(summary.id()))
                .toList();
    }

    public GroupOverview getGroupDetail(UUID groupId, User teacher) {
        requireTeacher(teacher);
        studyGroups.requireMembership(teacher.getId(), groupId);
        return buildGroupOverview(groupId);
    }

    /** Students at risk: struggling with the material, or not engaging with it at all. */
    public List<StudentOverview> identifyStrugglingStudents(UUID groupId, User teacher) {
        requireTeacher(teacher);
        studyGroups.requireMembership(teacher.getId(), groupId);
        return studentsOf(groupId).stream()
                .filter(s -> !"ACTIVE".equals(s.getStatus()))
                .toList();
    }

    /**
     * The dashboard: every group the teacher belongs to, and every student across them.
     *
     * <p>A student in two of the teacher's groups appears once in {@code students}, with
     * both group names, and counts once in the totals. Counting them twice would inflate
     * exactly the figures — how many students, how many struggling — a teacher acts on.
     */
    public TeacherDashboard overview(User teacher) {
        requireTeacher(teacher);
        List<GroupOverview> groups = getMyGroups(teacher);

        Map<UUID, StudentOverview> distinct = new LinkedHashMap<>();
        for (GroupOverview group : groups) {
            for (StudentOverview s : group.getStudents()) {
                StudentOverview seen = distinct.computeIfAbsent(s.getUserId(), id -> copyOf(s));
                seen.getGroupNames().add(group.getGroupName());
            }
        }
        List<StudentOverview> students = distinct.values().stream()
                .sorted(Comparator.comparingInt(StudentOverview::getTotalXp).reversed())
                .toList();

        return TeacherDashboard.builder()
                .totalGroups(groups.size())
                .totalStudents(students.size())
                .totalXp(students.stream().mapToInt(StudentOverview::getTotalXp).sum())
                .averageQuizScore(averageOf(students))
                .strugglingCount(count(students, "STRUGGLING"))
                .inactiveCount(count(students, "INACTIVE"))
                .activeCount(count(students, "ACTIVE"))
                .totalQuizzesTaken(students.stream().mapToInt(StudentOverview::getQuizzesTaken).sum())
                .totalGuidesCompleted(students.stream().mapToInt(StudentOverview::getGuidesCompleted).sum())
                .groups(groups)
                .students(students)
                .build();
    }

    /**
     * The single definition of a student's state.
     *
     * <p>Struggling is about results: a quiz average below 60%. Inactive is about
     * engagement: nothing earned and no guide made. A student who has done some work
     * and passes their quizzes is active, however little the work.
     */
    static String classify(int xp, long guides, Double averageQuizScore) {
        if (averageQuizScore != null && averageQuizScore < STRUGGLING_BELOW) {
            return "STRUGGLING";
        }
        if (xp == 0 && guides == 0) {
            return "INACTIVE";
        }
        return "ACTIVE";
    }

    private List<StudentOverview> studentsOf(UUID groupId) {
        return studyGroups.memberIdsOf(groupId).stream()
                .map(userRepository::findById)
                .flatMap(java.util.Optional::stream)
                .filter(u -> u.getAccountType() == AccountType.STUDENT)
                .map(this::buildStudentOverview)
                .toList();
    }

    private GroupOverview buildGroupOverview(UUID groupId) {
        var group = studyGroups.find(groupId)
                .orElseThrow(() -> ApiException.notFound("Group not found"));
        var memberIds = studyGroups.memberIdsOf(groupId);
        List<StudentOverview> students = studentsOf(groupId);

        return GroupOverview.builder()
                .groupId(group.id())
                .groupName(group.name())
                .memberCount(memberIds.size())
                .studentCount(students.size())
                .strugglingCount(count(students, "STRUGGLING"))
                .inactiveCount(count(students, "INACTIVE"))
                .totalGroupXp(students.stream().mapToInt(StudentOverview::getTotalXp).sum())
                .averageQuizScore(averageOf(students))
                .students(students)
                .createdAt(group.createdAt())
                .build();
    }

    private StudentOverview buildStudentOverview(User user) {
        int xp = gamification.totalXpFor(user.getId());
        long guides = studyGuides.countForUser(user.getId());
        long quizzes = quizAttempts.countForUser(user.getId());
        Double avgScore = quizAttempts.averageScoreForUser(user.getId());

        return StudentOverview.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .totalXp(xp)
                .level(gamification.levelFor(user.getId()))
                .guidesCompleted((int) guides)
                .quizzesTaken((int) quizzes)
                .averageQuizScore(avgScore != null ? round1(avgScore) : null)
                .status(classify(xp, guides, avgScore))
                .groupNames(new ArrayList<>())
                .build();
    }

    private static StudentOverview copyOf(StudentOverview s) {
        return s.toBuilder().groupNames(new ArrayList<>()).build();
    }

    private static int count(List<StudentOverview> students, String status) {
        return (int) students.stream().filter(s -> status.equals(s.getStatus())).count();
    }

    /**
     * Mean of the students who have a quiz score at all.
     *
     * <p>Null, not 0, when none has — a group that has not started quizzes has no
     * average, and showing "0 %" would read as a group that is failing every one.
     */
    private static Double averageOf(List<StudentOverview> students) {
        var scores = students.stream()
                .map(StudentOverview::getAverageQuizScore)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue);
        var avg = scores.average();
        return avg.isPresent() ? round1(avg.getAsDouble()) : null;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
