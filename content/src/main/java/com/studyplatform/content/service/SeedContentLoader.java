package com.studyplatform.content.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.content.entity.Course;
import com.studyplatform.content.enums.CourseStatus;
import com.studyplatform.content.repository.CourseRepository;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Installs the public course library on a fresh deployment.
 *
 * <p>Without it a visitor who has not registered lands on an empty catalogue and has no
 * way to judge whether the platform is worth signing up for — which is the whole point
 * of having a guest experience at all.
 *
 * <p>Idempotent by design: it runs on every boot and matches courses by slug, updating
 * its own rows and creating what is missing. Re-running is therefore safe, and fixing a
 * typo in the seed file is a redeploy rather than a manual database edit.
 *
 * <p>It will never touch a course a person wrote. Only rows it created carry
 * {@code seed = true}, and only those are considered.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SeedContentLoader {

    /**
     * Owner of seeded rows.
     *
     * <p>A real account rather than a null author, so every existing query that joins an
     * author keeps working. It has no usable password hash, so it cannot be signed in
     * to.
     */
    private static final String SEED_ACCOUNT_EMAIL = "library@edunova.internal";

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.seed.enabled:true}")
    private boolean enabled;

    @Value("${app.seed.file:seed/courses.json}")
    private String seedFile;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void load() {
        if (!enabled) {
            log.info("Seed content loading is disabled.");
            return;
        }

        JsonNode root;
        try (var stream = new ClassPathResource(seedFile).getInputStream()) {
            root = objectMapper.readTree(stream);
        } catch (Exception e) {
            // Never fatal. A malformed seed file should not stop a deployment that is
            // otherwise healthy — an empty catalogue is a bad first impression, not an
            // outage.
            log.error("Could not read seed content from {}: {}", seedFile, e.getMessage());
            return;
        }

        User owner = seedAccount();
        int created = 0;
        int updated = 0;

        for (JsonNode node : root.path("courses")) {
            String slug = node.path("slug").asText();
            if (slug.isBlank()) {
                log.warn("Skipping a seed course with no slug");
                continue;
            }

            if (!isProperlyAttributed(node)) {
                // Attribution is a licence condition, not a nicety: CC BY material
                // without it is being used in breach. Refusing to install is the only
                // safe response.
                log.error("Skipping seed course '{}': missing source name, url or licence",
                        slug);
                continue;
            }

            Optional<Course> existing = courseRepository.findBySlugIncludingDrafts(slug);

            if (existing.isPresent() && !existing.get().isSeed()) {
                log.warn("Skipping seed course '{}': a user-authored course owns that slug",
                        slug);
                continue;
            }

            Course course = existing.orElseGet(() -> Course.builder()
                    .slug(slug)
                    .author(owner)
                    .seed(true)
                    .build());

            boolean isNew = course.getId() == null;

            course.setTitle(node.path("title").asText());
            course.setSummary(node.path("summary").asText(null));
            course.setDomain(node.path("domain").asText(null));
            course.setLevel(parseLevel(node.path("level").asText(null)));
            course.setContent(node.path("content").toString());
            course.setSourceName(node.path("sourceName").asText());
            course.setSourceUrl(node.path("sourceUrl").asText());
            course.setLicence(node.path("licence").asText());
            // A cover photo shipped with the library, when there is one. Photo credits:
            // seed/covers/CREDITS.md.
            if (new ClassPathResource("seed/covers/" + slug + ".jpg").exists()) {
                course.setCoverImageUrl("/api/public/course-covers/" + slug + ".jpg");
            }
            course.setStatus(CourseStatus.PUBLISHED);
            if (course.getPublishedAt() == null) {
                course.setPublishedAt(Instant.now());
            }

            courseRepository.save(course);
            if (isNew) {
                created++;
            } else {
                updated++;
            }
        }

        if (created > 0 || updated > 0) {
            log.info("Seed library: {} course(s) created, {} refreshed", created, updated);
        }
    }

    /** All three fields, or the attribution is not usable. */
    private boolean isProperlyAttributed(JsonNode node) {
        return !node.path("sourceName").asText("").isBlank()
                && !node.path("sourceUrl").asText("").isBlank()
                && !node.path("licence").asText("").isBlank();
    }

    private User seedAccount() {
        return userRepository.findByEmail(SEED_ACCOUNT_EMAIL)
                .orElseGet(() -> userRepository.save(User.builder()
                        .email(SEED_ACCOUNT_EMAIL)
                        // Not a valid bcrypt hash, so no password can ever match it.
                        .passwordHash("!seed-account-cannot-sign-in")
                        .firstName("EduNova")
                        .lastName("Library")
                        .accountType(AccountType.TEACHER)
                        .emailVerified(true)
                        .build()));
    }

    private com.studyplatform.core.enums.EducationLevel parseLevel(String level) {
        if (level == null || level.isBlank()) {
            return null;
        }
        try {
            return com.studyplatform.core.enums.EducationLevel.valueOf(level);
        } catch (IllegalArgumentException e) {
            log.warn("Unknown education level in seed content: {}", level);
            return null;
        }
    }
}
