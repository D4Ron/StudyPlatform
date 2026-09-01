package com.studyplatform.app.service;

import com.studyplatform.app.dto.teacher.GroupOverview;
import com.studyplatform.app.dto.teacher.StudentOverview;
import com.studyplatform.groups.entity.GroupMember;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.spi.StudyGroupLookup;
import com.studyplatform.core.spi.QuizAttemptLookup;
import com.studyplatform.core.spi.GamificationLookup;
import com.studyplatform.core.spi.StudyGuideLookup;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.app.repository.*;
import com.studyplatform.core.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TeacherService {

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

    public List<StudentOverview> identifyStrugglingStudents(UUID groupId, User teacher) {
        requireTeacher(teacher);
        studyGroups.requireMembership(teacher.getId(), groupId);

        return studyGroups.memberIdsOf(groupId).stream()
                .map(userRepository::findById)
                .flatMap(java.util.Optional::stream)
                .map(this::buildStudentOverview)
                .filter(s -> {
                    if (s.getAverageQuizScore() != null && s.getAverageQuizScore() < 60) return true;
                    if (s.getTotalXp() < 50 && s.getGuidesCompleted() == 0) return true;
                    return false;
                })
                .toList();
    }

    private GroupOverview buildGroupOverview(UUID groupId) {
        var group = studyGroups.find(groupId)
                .orElseThrow(() -> ApiException.notFound("Group not found"));
        var memberIds = studyGroups.memberIdsOf(groupId);

        List<StudentOverview> students = memberIds.stream()
                .map(userRepository::findById)
                .flatMap(java.util.Optional::stream)
                .map(this::buildStudentOverview)
                .toList();

        int totalXp = students.stream().mapToInt(StudentOverview::getTotalXp).sum();
        Double avgScore = students.stream()
                .filter(s -> s.getAverageQuizScore() != null)
                .mapToDouble(StudentOverview::getAverageQuizScore)
                .average().orElse(0.0);

        return GroupOverview.builder()
                .groupId(group.id())
                .groupName(group.name())
                .memberCount(memberIds.size())
                .totalGroupXp(totalXp)
                .averageQuizScore(Math.round(avgScore * 10.0) / 10.0)
                .students(students)
                .createdAt(group.createdAt())
                .build();
    }

    private StudentOverview buildStudentOverview(User user) {
        int xp = gamification.totalXpFor(user.getId());
        long guides = studyGuides.countForUser(user.getId());
        long quizzes = quizAttempts.countForUser(user.getId());
        Double avgScore = quizAttempts.averageScoreForUser(user.getId());
        int level = gamification.levelFor(user.getId());

        String status = "ACTIVE";
        if (avgScore != null && avgScore < 60) status = "STRUGGLING";
        else if (xp == 0 && guides == 0) status = "INACTIVE";

        return StudentOverview.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .totalXp(xp)
                .level(level)
                .guidesCompleted((int) guides)
                .quizzesTaken((int) quizzes)
                .averageQuizScore(avgScore != null ? Math.round(avgScore * 10.0) / 10.0 : null)
                .status(status)
                .build();
    }
}
