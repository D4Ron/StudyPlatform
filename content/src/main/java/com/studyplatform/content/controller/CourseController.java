package com.studyplatform.content.controller;

import com.studyplatform.content.dto.course.CourseRequest;
import com.studyplatform.content.dto.course.CourseResponse;
import com.studyplatform.content.dto.course.CourseSummaryResponse;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.content.service.CourseService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Course authoring. Reading published courses is unauthenticated and lives in
 * {@link PublicController}.
 */
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
@Tag(name = "Courses", description = "Authoring and managing courses")
public class CourseController {

    private final CourseService courseService;

    @GetMapping("/mine")
    public ResponseEntity<List<CourseSummaryResponse>> listMine(
            @CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(courseService.listMine(principal.getId()));
    }

    @GetMapping("/{courseId}")
    public ResponseEntity<CourseResponse> getOwned(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID courseId) {
        return ResponseEntity.ok(courseService.getOwned(courseId, principal.getId()));
    }

    @PostMapping
    public ResponseEntity<CourseResponse> create(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody CourseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseService.create(principal.getUser(), request));
    }

    @PutMapping("/{courseId}")
    public ResponseEntity<CourseResponse> update(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID courseId,
            @Valid @RequestBody CourseRequest request) {
        return ResponseEntity.ok(courseService.update(courseId, principal.getId(), request));
    }

    @PostMapping("/{courseId}/publish")
    public ResponseEntity<CourseResponse> publish(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID courseId) {
        return ResponseEntity.ok(courseService.publish(courseId, principal.getId()));
    }

    @PostMapping("/{courseId}/unpublish")
    public ResponseEntity<CourseResponse> unpublish(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID courseId) {
        return ResponseEntity.ok(courseService.unpublish(courseId, principal.getId()));
    }

    @DeleteMapping("/{courseId}")
    public ResponseEntity<Void> delete(
            @CurrentUser UserPrincipal principal,
            @PathVariable UUID courseId) {
        courseService.delete(courseId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    /** Returns {@code { "url": "/api/public/media/…" }} for embedding in course content. */
    @PostMapping(value = "/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadMedia(
            @CurrentUser UserPrincipal principal,
            @RequestParam("file") MultipartFile file) {
        String url = courseService.storeMedia(principal.getUser(), file);
        return ResponseEntity.ok(Map.of("url", url));
    }
}
