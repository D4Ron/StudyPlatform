package com.studyplatform.teacher;

import com.studyplatform.app.dto.teacher.StudentOverview;
import com.studyplatform.app.dto.teacher.TeacherDashboard;
import com.studyplatform.app.service.TeacherService;
import com.studyplatform.assessment.entity.Quiz;
import com.studyplatform.assessment.entity.QuizAttempt;
import com.studyplatform.assessment.repository.QuizAttemptRepository;
import com.studyplatform.assessment.repository.QuizRepository;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.Difficulty;
import com.studyplatform.core.enums.QuizType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import com.studyplatform.gamification.entity.XpLog;
import com.studyplatform.gamification.repository.XpLogRepository;
import com.studyplatform.groups.dto.group.CreateGroupRequest;
import com.studyplatform.groups.dto.group.GroupResponse;
import com.studyplatform.groups.dto.group.JoinGroupRequest;
import com.studyplatform.groups.service.GroupService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The teacher dashboard: the endpoint the web page needed, and the two rules it shows.
 */
class TeacherOverviewTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private UserRepository users;
    @Autowired private GroupService groupService;
    @Autowired private TeacherService teacherService;
    @Autowired private XpLogRepository xp;
    @Autowired private QuizRepository quizzes;
    @Autowired private QuizAttemptRepository attempts;

    private User teacher;
    private GroupResponse groupA;
    private GroupResponse groupB;

    @BeforeEach
    void setUp() {
        teacher = user("teacher", AccountType.TEACHER);
        groupA = group("L3 GL — A");
        groupB = group("L3 GL — B");
    }

    private User user(String prefix, AccountType type) {
        return users.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Kossi").lastName(prefix)
                .accountType(type).emailVerified(true).build());
    }

    private GroupResponse group(String name) {
        CreateGroupRequest r = new CreateGroupRequest();
        r.setName(name);
        return groupService.create(teacher, r);
    }

    private void join(User u, GroupResponse g) {
        JoinGroupRequest r = new JoinGroupRequest();
        r.setInviteCode(g.getInviteCode());
        groupService.join(u, r);
    }

    private void earn(User u, int amount) {
        xp.save(XpLog.builder().user(u).xpEarned(amount).source("TEST")
                .earnedAt(Instant.now()).build());
    }

    private void score(User u, int outOf10) {
        Quiz quiz = quizzes.save(Quiz.builder().user(u).title("SQL").topic("SQL")
                .difficulty(Difficulty.EASY).quizType(QuizType.STANDARD).questionCount(1)
                .questions("[]").createdAt(Instant.now()).build());
        attempts.save(QuizAttempt.builder().user(u).quiz(quiz)
                .score(outOf10).totalPoints(10).correctCount(outOf10 / 10).totalQuestions(1)
                .answers("[]").timeTakenSeconds(30).completedAt(Instant.now()).build());
    }

    @Test
    @DisplayName("the teacher is a member of their groups, not one of their students")
    void teacherIsNotAssessed() {
        User student = user("student", AccountType.STUDENT);
        join(student, groupA);

        TeacherDashboard d = teacherService.overview(teacher);

        assertThat(d.getStudents()).extracting(StudentOverview::getUserId)
                .containsExactly(student.getId())
                .doesNotContain(teacher.getId());
        var a = d.getGroups().stream().filter(g -> g.getGroupId().equals(groupA.getId())).findFirst().orElseThrow();
        assertThat(a.getMemberCount()).isEqualTo(2);
        assertThat(a.getStudentCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("a student in two of the teacher's groups counts once, with both names")
    void studentInTwoGroupsCountsOnce() {
        User student = user("both", AccountType.STUDENT);
        join(student, groupA);
        join(student, groupB);

        TeacherDashboard d = teacherService.overview(teacher);

        assertThat(d.getTotalStudents()).isEqualTo(1);
        assertThat(d.getStudents()).singleElement().satisfies(s ->
                assertThat(s.getGroupNames()).containsExactlyInAnyOrder("L3 GL — A", "L3 GL — B"));
    }

    @Test
    @DisplayName("with no quizzes taken, the average is absent rather than 0 %")
    void noQuizzesMeansNoAverage() {
        join(user("fresh", AccountType.STUDENT), groupA);

        TeacherDashboard d = teacherService.overview(teacher);

        assertThat(d.getAverageQuizScore()).isNull();
        assertThat(d.getGroups()).allSatisfy(g -> assertThat(g.getAverageQuizScore()).isNull());
    }

    @Test
    @DisplayName("the struggling list and each student's status use one definition")
    void oneDefinitionOfStruggling() {
        User working = user("working", AccountType.STUDENT);
        earn(working, 30);                    // has done something, passes what they take
        score(working, 8);
        User failing = user("failing", AccountType.STUDENT);
        earn(failing, 40);
        score(failing, 4);                    // 40 %
        User absent = user("absent", AccountType.STUDENT);   // nothing at all
        join(working, groupA);
        join(failing, groupA);
        join(absent, groupA);

        var listed = teacherService.identifyStrugglingStudents(groupA.getId(), teacher);
        var statuses = teacherService.overview(teacher).getStudents();

        assertThat(statuses).filteredOn(s -> s.getUserId().equals(working.getId()))
                .singleElement().extracting(StudentOverview::getStatus).isEqualTo("ACTIVE");
        assertThat(statuses).filteredOn(s -> s.getUserId().equals(failing.getId()))
                .singleElement().extracting(StudentOverview::getStatus).isEqualTo("STRUGGLING");
        assertThat(statuses).filteredOn(s -> s.getUserId().equals(absent.getId()))
                .singleElement().extracting(StudentOverview::getStatus).isEqualTo("INACTIVE");

        assertThat(listed).extracting(StudentOverview::getUserId)
                .as("listed exactly when the status says at risk — the old rule disagreed")
                .containsExactlyInAnyOrder(failing.getId(), absent.getId());
    }

    @Test
    @DisplayName("the endpoint the web dashboard calls answers, in the shape it reads")
    void overviewEndpoint() throws Exception {
        join(user("student", AccountType.STUDENT), groupA);

        mockMvc.perform(get("/api/teacher/overview")
                        .header("Authorization", "Bearer "
                                + tokens.generateAccessToken(teacher.getId(), teacher.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalGroups").value(2))
                .andExpect(jsonPath("$.totalStudents").value(1))
                .andExpect(jsonPath("$.groups[0].studentCount").exists())
                .andExpect(jsonPath("$.students[0].fullName").exists())
                .andExpect(jsonPath("$.students[0].groupNames").isArray());
    }

    @Test
    @DisplayName("a student is refused the teacher dashboard")
    void studentsAreRefused() throws Exception {
        User student = user("nosy", AccountType.STUDENT);

        mockMvc.perform(get("/api/teacher/overview")
                        .header("Authorization", "Bearer "
                                + tokens.generateAccessToken(student.getId(), student.getEmail())))
                .andExpect(status().isForbidden());
    }
}
