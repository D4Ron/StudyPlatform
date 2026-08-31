package com.studyplatform.assessment.controller;

import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.assessment.dto.quiz.*;
import com.studyplatform.core.entity.User;
import com.studyplatform.jobs.enums.JobType;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.jobs.service.JobService;
import com.studyplatform.assessment.service.QuizService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/quizzes")
@RequiredArgsConstructor
public class QuizController {

    private final QuizService quizService;
    private final JobService jobService;

    /**
     * Starts quiz generation and returns a job, not the quiz — the LLM call takes
     * tens of seconds. The finished quiz arrives over {@code /topic/jobs/{userId}}
     * with {@code resultType = "quiz"}.
     */
    @PostMapping("/generate")
    public ResponseEntity<JobResponse> generate(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody GenerateQuizRequest request) {

        User user = principal.getUser();
        JobResponse job = jobService.submit(
                user, JobType.QUIZ_GENERATION, "Quiz : " + request.getTopic(),
                () -> {
                    QuizResponse quiz = quizService.generate(user, request);
                    return JobService.JobOutcome.of(quiz.getId(), "quiz");
                });

        return ResponseEntity.accepted().body(job);
    }

    /** Builds a quiz from an existing guide, reusing that guide's topic and content. */
    @PostMapping("/generate-from-guide/{guideId}")
    public ResponseEntity<JobResponse> generateFromGuide(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID guideId) {

        User user = principal.getUser();
        JobResponse job = jobService.submit(
                user, JobType.QUIZ_FROM_GUIDE, "Quiz depuis le guide",
                () -> {
                    QuizResponse quiz = quizService.generateFromGuide(user, guideId);
                    return JobService.JobOutcome.of(quiz.getId(), "quiz");
                });

        return ResponseEntity.accepted().body(job);
    }

    @PostMapping("/submit")
    public ResponseEntity<QuizAttemptResponse> submit(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody SubmitQuizRequest request) {
        return ResponseEntity.ok(quizService.submit(principal.getUser(), request));
    }

    @GetMapping
    public ResponseEntity<List<QuizListResponse>> listMine(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(quizService.listByUser(principal.getId()));
    }

    @GetMapping("/{quizId}")
    public ResponseEntity<QuizResponse> getById(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID quizId) {
        return ResponseEntity.ok(quizService.getById(quizId, principal.getId()));
    }

    @GetMapping("/{quizId}/attempts")
    public ResponseEntity<List<QuizAttemptResponse>> getAttempts(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID quizId) {
        return ResponseEntity.ok(quizService.getAttempts(quizId, principal.getId()));
    }

    @GetMapping("/attempts/mine")
    public ResponseEntity<List<QuizAttemptResponse>> getMyAttempts(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(quizService.getMyAttempts(principal.getId()));
    }

    @DeleteMapping("/{quizId}")
    public ResponseEntity<Void> delete(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID quizId) {
        quizService.delete(quizId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
