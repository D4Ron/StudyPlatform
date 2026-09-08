package com.studyplatform.study.controller;

import com.studyplatform.study.dto.stats.DashboardStatsResponse;
import com.studyplatform.study.dto.stats.StreakResponse;
import com.studyplatform.study.dto.stats.StudySessionRequest;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.study.service.StatsService;
import com.studyplatform.study.service.StreakService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;
    private final StreakService streakService;

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardStatsResponse> getDashboard(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(statsService.getDashboardStats(principal.getId()));
    }

    /** Consecutive days studied. See {@link StreakService} for what "a day" means here. */
    @GetMapping("/streak")
    public ResponseEntity<StreakResponse> getStreak(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(streakService.forUser(principal.getId()));
    }

    @PostMapping("/sessions")
    public ResponseEntity<Map<String, String>> logSession(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody StudySessionRequest request) {
        statsService.logSession(principal.getUser(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Study session logged"));
    }
}
