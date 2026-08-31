package com.studyplatform.study.controller;

import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.study.dto.recommendation.RecommendationResponse;
import com.studyplatform.core.entity.User;
import com.studyplatform.jobs.enums.JobType;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.jobs.service.JobService;
import com.studyplatform.study.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final JobService jobService;

    @GetMapping
    public ResponseEntity<List<RecommendationResponse>> getRecommendations(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(recommendationService.getRecommendations(principal.getId()));
    }

    /**
     * Returns a job rather than a bare acknowledgement, so the task tray can show
     * progress and tell the user when new recommendations are ready.
     */
    @PostMapping("/generate")
    public ResponseEntity<JobResponse> triggerGeneration(@CurrentUser UserPrincipal principal) {
        User user = principal.getUser();

        JobResponse job = jobService.submit(
                user, JobType.RECOMMENDATIONS, "Recommandations",
                () -> {
                    recommendationService.generateForUser(user);
                    // Recommendations have no page of their own to open, so the client
                    // gets the list inline instead of a navigation target.
                    return JobService.JobOutcome.payloadOnly(
                            recommendationService.getRecommendations(user.getId()));
                });

        return ResponseEntity.accepted().body(job);
    }

    @PostMapping("/{recommendationId}/acted")
    public ResponseEntity<Void> markActedOn(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID recommendationId) {
        recommendationService.markActedOn(recommendationId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
