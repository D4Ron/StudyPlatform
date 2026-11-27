package com.studyplatform.content.controller;

import com.studyplatform.content.dto.course.CourseResponse;
import com.studyplatform.content.dto.course.CourseSummaryResponse;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.content.service.CourseService;
import com.studyplatform.core.storage.StorageService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;

/**
 * Unauthenticated read-only surface backing the guest experience — the landing page,
 * the course catalog, and the course reader.
 *
 * <p>Everything here must be safe to serve to an anonymous visitor: published courses
 * only, no user data, and no write operations.
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Public", description = "Guest-browsable content, no authentication required")
public class PublicController {

    /** Media reads are confined to this prefix so the endpoint cannot serve documents. */
    private static final String MEDIA_PREFIX = "courses/media/";

    private final CourseService courseService;
    private final StorageService storageService;

    @GetMapping("/courses")
    public ResponseEntity<List<CourseSummaryResponse>> listPublished(
            @RequestParam(required = false) String domain,
            @RequestParam(defaultValue = "24") int limit) {
        return ResponseEntity.ok(courseService.listPublished(domain, limit));
    }

    @GetMapping("/courses/{slug}")
    public ResponseEntity<CourseResponse> getBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(courseService.getPublishedBySlug(slug));
    }

    /**
     * The cover photo of a seed-library course, shipped inside the application.
     *
     * <p>The slug is matched against a strict pattern before it becomes part of a
     * classpath path, so nothing outside {@code seed/covers/} can be named.
     */
    @GetMapping("/course-covers/{slug}.jpg")
    public ResponseEntity<Resource> seedCover(@PathVariable String slug) {
        if (!slug.matches("[a-z0-9-]{1,80}")) {
            throw ApiException.notFound("Cover not found");
        }
        Resource cover = new org.springframework.core.io.ClassPathResource("seed/covers/" + slug + ".jpg");
        if (!cover.exists()) {
            throw ApiException.notFound("Cover not found");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(cover);
    }

    /**
     * Serves an image or video embedded in course content.
     *
     * <p>The key is taken from the URL, so it is validated rather than trusted: it must
     * sit under {@link #MEDIA_PREFIX} and must not contain traversal segments. Without
     * both checks this endpoint would expose every object in the store, including
     * private user documents.
     */
    @GetMapping("/media/{*key}")
    public ResponseEntity<Resource> media(@PathVariable String key) {
        String cleaned = key.startsWith("/") ? key.substring(1) : key;

        if (cleaned.contains("..") || cleaned.contains("\\") || !cleaned.startsWith(MEDIA_PREFIX)) {
            log.warn("Rejected public media request for key '{}'", cleaned);
            throw ApiException.notFound("Media not found");
        }

        Resource resource = storageService.loadAsResource(cleaned);
        if (resource == null || !resource.exists()) {
            throw ApiException.notFound("Media not found");
        }

        MediaType contentType = MediaTypeFactory.getMediaType(resource)
                .orElse(MediaType.APPLICATION_OCTET_STREAM);

        return ResponseEntity.ok()
                .contentType(contentType)
                // Keys embed a UUID, so a stored object never changes under the same URL.
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(resource);
    }
}
