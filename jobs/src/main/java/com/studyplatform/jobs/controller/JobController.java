package com.studyplatform.jobs.controller;

import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.jobs.service.JobService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Backs the global task tray. Live progress arrives over {@code /topic/jobs/{userId}};
 * this endpoint rebuilds the tray after a page reload.
 */
@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
@Tag(name = "Jobs", description = "Background task tracking")
public class JobController {

    private final JobService jobService;

    @GetMapping("/mine")
    public ResponseEntity<List<JobResponse>> listMine(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(jobService.listMine(principal.getId()));
    }

    /**
     * One job by id.
     *
     * <p>The web follows jobs over the WebSocket, but the mobile client has no socket
     * yet and needs to poll. Polling {@code /mine} to find one job means fetching the
     * whole tray every couple of seconds on a metered connection, which is precisely
     * the sort of waste this platform is meant to avoid.
     */
    @GetMapping("/{jobId}")
    public ResponseEntity<JobResponse> getById(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID jobId) {
        return ResponseEntity.ok(jobService.getOwned(jobId, principal.getId()));
    }
}
