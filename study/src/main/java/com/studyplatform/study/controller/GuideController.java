package com.studyplatform.study.controller;

import com.studyplatform.study.dto.guide.GenerateGuideRequest;
import com.studyplatform.study.dto.guide.GuideListResponse;
import com.studyplatform.study.dto.guide.GuideResponse;
import com.studyplatform.jobs.dto.job.JobResponse;
import com.studyplatform.study.entity.StudyGuide;
import com.studyplatform.core.entity.User;
import com.studyplatform.jobs.enums.JobType;
import com.studyplatform.study.export.PdfExportService;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.study.service.GuideService;
import com.studyplatform.jobs.service.JobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/guides")
@RequiredArgsConstructor
public class GuideController {

    private final GuideService guideService;
    private final PdfExportService pdfExportService;
    private final JobService jobService;

    /**
     * Starts guide generation and returns a job, not the guide — the LLM call takes
     * tens of seconds. The finished guide arrives over {@code /topic/jobs/{userId}}
     * with {@code resultType = "guide"}.
     */
    @PostMapping("/generate")
    public ResponseEntity<JobResponse> generate(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody GenerateGuideRequest request) {

        User user = principal.getUser();

        // Refuse a document or topic the caller cannot open now, on this request,
        // rather than as a background job that fails a few seconds later.
        guideService.authorizeSources(user, request);

        JobResponse job = jobService.submit(
                user, JobType.GUIDE_GENERATION, "Guide : " + request.getTopic(),
                () -> {
                    GuideResponse guide = guideService.generate(user, request);
                    return JobService.JobOutcome.of(guide.getId(), "guide");
                });

        return ResponseEntity.accepted().body(job);
    }

    /** Produces a translated copy of a guide as a new guide. */
    @PostMapping("/{guideId}/translate")
    public ResponseEntity<JobResponse> translate(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID guideId,
            @RequestParam String lang) {

        User user = principal.getUser();
        JobResponse job = jobService.submit(
                user, JobType.GUIDE_TRANSLATION, "Traduction (" + lang + ")",
                () -> {
                    GuideResponse translated = guideService.translate(user, guideId, lang);
                    return JobService.JobOutcome.of(translated.getId(), "guide");
                });

        return ResponseEntity.accepted().body(job);
    }

    @GetMapping
    public ResponseEntity<List<GuideListResponse>> listMine(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(guideService.listByUser(principal.getId()));
    }

    @GetMapping("/{guideId}")
    public ResponseEntity<GuideResponse> getById(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID guideId) {
        return ResponseEntity.ok(guideService.getById(guideId, principal.getId()));
    }

    @GetMapping("/{guideId}/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID guideId) {

        // Verify access
        guideService.getById(guideId, principal.getId());

        StudyGuide guide = guideService.getEntity(guideId);
        byte[] pdf = pdfExportService.exportGuide(guide);

        String filename = guide.getTitle().replaceAll("[^a-zA-Z0-9 ]", "")
                .replaceAll("\\s+", "_") + ".pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .body(pdf);
    }

    @DeleteMapping("/{guideId}")
    public ResponseEntity<Void> delete(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID guideId) {
        guideService.delete(guideId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
