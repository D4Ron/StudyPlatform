package com.studyplatform.content.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.studyplatform.content.dto.course.CourseRequest;
import com.studyplatform.content.dto.course.CourseResponse;
import com.studyplatform.content.dto.course.CourseSummaryResponse;
import com.studyplatform.content.entity.Course;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.content.enums.CourseStatus;
import com.studyplatform.core.enums.EducationLevel;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.content.repository.CourseRepository;
import com.studyplatform.core.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class CourseService {

    private static final String EMPTY_CONTENT = "{\"chapters\":[]}";
    private static final int MAX_PUBLIC_LIMIT = 100;

    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private static final Set<String> ALLOWED_MEDIA_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp", "image/svg+xml",
            "video/mp4", "video/webm");

    private static final long MAX_MEDIA_BYTES = 20L * 1024 * 1024; // 20 MB

    private final CourseRepository courseRepository;
    private final StorageService storageService;
    private final ObjectMapper objectMapper;

    // ── Authoring ─────────────────────────────────────────────

    public List<CourseSummaryResponse> listMine(UUID authorId) {
        return courseRepository.findByAuthor(authorId).stream()
                .map(this::toSummary)
                .toList();
    }

    public CourseResponse getOwned(UUID courseId, UUID authorId) {
        return toResponse(requireOwned(courseId, authorId));
    }

    @Transactional
    public CourseResponse create(User author, CourseRequest request) {
        requireTeacher(author);

        Course course = Course.builder()
                .author(author)
                .title(request.getTitle())
                .slug(generateUniqueSlug(request.getTitle()))
                .summary(request.getSummary())
                .domain(request.getDomain())
                .level(parseLevel(request.getLevel()))
                .coverImageUrl(request.getCoverImageUrl())
                .content(serializeContent(request.getContent()))
                .status(CourseStatus.DRAFT)
                .build();

        course = courseRepository.save(course);
        log.info("Course '{}' created by {}", course.getTitle(), author.getEmail());
        return toResponse(course);
    }

    @Transactional
    public CourseResponse update(UUID courseId, UUID authorId, CourseRequest request) {
        Course course = requireOwned(courseId, authorId);

        // The slug is part of the public URL; re-deriving it on every title edit would
        // break links already shared. Only a course that has never been published gets
        // a fresh slug.
        if (course.getPublishedAt() == null && !course.getTitle().equals(request.getTitle())) {
            course.setSlug(generateUniqueSlug(request.getTitle()));
        }

        course.setTitle(request.getTitle());
        course.setSummary(request.getSummary());
        course.setDomain(request.getDomain());
        course.setLevel(parseLevel(request.getLevel()));
        course.setCoverImageUrl(request.getCoverImageUrl());
        course.setContent(serializeContent(request.getContent()));

        return toResponse(courseRepository.save(course));
    }

    @Transactional
    public CourseResponse publish(UUID courseId, UUID authorId) {
        Course course = requireOwned(courseId, authorId);

        if (course.getStatus() == CourseStatus.PUBLISHED) {
            return toResponse(course);
        }

        JsonNode content = parseContent(course.getContent());
        if (!content.hasNonNull("chapters") || content.get("chapters").isEmpty()) {
            throw ApiException.badRequest("Add at least one chapter before publishing.");
        }

        course.setStatus(CourseStatus.PUBLISHED);
        if (course.getPublishedAt() == null) {
            course.setPublishedAt(Instant.now());
        }

        log.info("Course '{}' published", course.getTitle());
        return toResponse(courseRepository.save(course));
    }

    @Transactional
    public CourseResponse unpublish(UUID courseId, UUID authorId) {
        Course course = requireOwned(courseId, authorId);
        course.setStatus(CourseStatus.DRAFT);
        return toResponse(courseRepository.save(course));
    }

    /**
     * Soft delete — the row is retained so the deletion can propagate to offline
     * clients on their next sync instead of the record simply disappearing.
     */
    @Transactional
    public void delete(UUID courseId, UUID authorId) {
        Course course = requireOwned(courseId, authorId);
        course.setDeleted(true);
        course.setDeletedAt(Instant.now());
        courseRepository.save(course);
        log.info("Course '{}' soft-deleted", course.getTitle());
    }

    // ── Media ─────────────────────────────────────────────────

    /**
     * Stores an image or video for use inside course content and returns the path the
     * reader will load it from. The returned value is a path, not an absolute URL, so
     * it stays valid across environments; the web client resolves it via
     * {@code CourseService.mediaUrl()}.
     */
    public String storeMedia(User author, MultipartFile file) {
        requireTeacher(author);

        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("No file was uploaded.");
        }
        if (file.getSize() > MAX_MEDIA_BYTES) {
            throw ApiException.badRequest("Media must be 20 MB or smaller.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MEDIA_TYPES.contains(contentType)) {
            throw ApiException.badRequest(
                    "Unsupported media type. Allowed: PNG, JPEG, GIF, WebP, SVG, MP4, WebM.");
        }

        String key = "courses/media/" + UUID.randomUUID() + "_" + sanitize(file.getOriginalFilename());
        storageService.store(file, key);

        return "/api/public/media/" + key;
    }

    // ── Public catalog ────────────────────────────────────────

    public List<CourseSummaryResponse> listPublished(String domain, int limit) {
        int capped = Math.max(1, Math.min(limit, MAX_PUBLIC_LIMIT));
        String filter = (domain == null || domain.isBlank()) ? null : domain;

        return courseRepository
                .findPublished(CourseStatus.PUBLISHED, filter, PageRequest.of(0, capped))
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional
    public CourseResponse getPublishedBySlug(String slug) {
        Course course = courseRepository
                .findBySlugAndStatus(slug, CourseStatus.PUBLISHED)
                .orElseThrow(() -> ApiException.notFound("Course not found"));

        courseRepository.incrementViewCount(course.getId());

        CourseResponse response = toResponse(course);
        // The increment above bypasses the entity, so reflect it in this response.
        response.setViewCount(course.getViewCount() + 1);
        return response;
    }

    // ── Helpers ───────────────────────────────────────────────

    private Course requireOwned(UUID courseId, UUID authorId) {
        Course course = courseRepository.findActiveById(courseId)
                .orElseThrow(() -> ApiException.notFound("Course not found"));

        if (!course.getAuthor().getId().equals(authorId)) {
            throw ApiException.forbidden("You can only manage your own courses.");
        }
        return course;
    }

    private void requireTeacher(User user) {
        if (user.getAccountType() != AccountType.TEACHER) {
            throw ApiException.forbidden("Only teacher accounts can author courses.");
        }
    }

    private EducationLevel parseLevel(String level) {
        if (level == null || level.isBlank()) {
            return null;
        }
        try {
            return EducationLevel.valueOf(level);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown education level: " + level);
        }
    }

    private String serializeContent(JsonNode content) {
        if (content == null || content.isNull()) {
            return EMPTY_CONTENT;
        }
        return content.toString();
    }

    private JsonNode parseContent(String raw) {
        try {
            return objectMapper.readTree(raw == null || raw.isBlank() ? EMPTY_CONTENT : raw);
        } catch (Exception e) {
            // Stored content is written by this service, so this means corruption
            // rather than bad input. Degrade to an empty document instead of 500-ing
            // the whole catalog.
            log.error("Unreadable course content, falling back to empty: {}", e.getMessage());
            ObjectNode fallback = objectMapper.createObjectNode();
            fallback.putArray("chapters");
            return fallback;
        }
    }

    /**
     * Builds a URL-safe slug and guarantees uniqueness by suffixing a counter.
     * Accents are stripped so French titles produce clean slugs.
     */
    private String generateUniqueSlug(String title) {
        String base = toSlug(title);
        if (base.isBlank()) {
            base = "cours";
        }

        String candidate = base;
        int suffix = 2;
        while (courseRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private String toSlug(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD);
        normalized = DIACRITICS.matcher(normalized).replaceAll("");
        String slug = NON_SLUG.matcher(normalized.toLowerCase(Locale.ROOT)).replaceAll("-");
        slug = slug.replaceAll("^-+|-+$", "");
        return slug.length() > 80 ? slug.substring(0, 80).replaceAll("-+$", "") : slug;
    }

    private String sanitize(String filename) {
        if (filename == null || filename.isBlank()) {
            return "media";
        }
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private int chapterCount(String rawContent) {
        JsonNode content = parseContent(rawContent);
        JsonNode chapters = content.get("chapters");
        return chapters != null && chapters.isArray() ? chapters.size() : 0;
    }

    private CourseResponse toResponse(Course course) {
        return CourseResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .summary(course.getSummary())
                .domain(course.getDomain())
                .level(course.getLevel() != null ? course.getLevel().name() : null)
                .coverImageUrl(course.getCoverImageUrl())
                .content(parseContent(course.getContent()))
                .status(course.getStatus().name())
                .viewCount(course.getViewCount())
                .authorId(course.getAuthor().getId())
                .authorName(authorName(course))
                .publishedAt(course.getPublishedAt())
                .createdAt(course.getCreatedAt())
                .updatedAt(course.getUpdatedAt())
                .sourceName(course.getSourceName())
                .sourceUrl(course.getSourceUrl())
                .licence(course.getLicence())
                .seed(course.isSeed())
                .build();
    }

    private CourseSummaryResponse toSummary(Course course) {
        return CourseSummaryResponse.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .summary(course.getSummary())
                .domain(course.getDomain())
                .level(course.getLevel() != null ? course.getLevel().name() : null)
                .coverImageUrl(course.getCoverImageUrl())
                .status(course.getStatus().name())
                .viewCount(course.getViewCount())
                .chapterCount(chapterCount(course.getContent()))
                .authorName(authorName(course))
                .publishedAt(course.getPublishedAt())
                .updatedAt(course.getUpdatedAt())
                .sourceName(course.getSourceName())
                .seed(course.isSeed())
                .build();
    }

    private String authorName(Course course) {
        User author = course.getAuthor();
        return author.getFirstName() + " " + author.getLastName();
    }
}
