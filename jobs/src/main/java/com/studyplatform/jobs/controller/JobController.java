package com.studyplatform.jobs.controller;

import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.jobs.service.JobService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
}
