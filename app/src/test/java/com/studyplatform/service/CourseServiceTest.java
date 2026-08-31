package com.studyplatform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.content.dto.course.CourseRequest;
import com.studyplatform.content.dto.course.CourseResponse;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.content.repository.CourseRepository;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.studyplatform.content.service.CourseService;

class CourseServiceTest extends AbstractIntegrationTest {

    @Autowired private CourseService courseService;
    @Autowired private CourseRepository courseRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ObjectMapper objectMapper;

    private User teacher;
    private User student;

    @BeforeEach
    void setUp() {
        teacher = userRepository.save(User.builder()
                .email("teacher-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x")
                .firstName("Ada")
                .lastName("Lovelace")
                .accountType(AccountType.TEACHER)
                .build());

        student = userRepository.save(User.builder()
                .email("student-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x")
                .firstName("Alan")
                .lastName("Turing")
                .accountType(AccountType.STUDENT)
                .build());
    }

    private CourseRequest request(String title) {
        CourseRequest r = new CourseRequest();
        r.setTitle(title);
        r.setSummary("A summary");
        r.setDomain("Informatique");
        r.setLevel("UNIVERSITY");
        r.setContent(chaptersWith("Chapitre 1"));
        return r;
    }

    private com.fasterxml.jackson.databind.JsonNode chaptersWith(String... titles) {
        var root = objectMapper.createObjectNode();
        var chapters = root.putArray("chapters");
        for (String t : titles) {
            var chapter = chapters.addObject();
            chapter.put("id", UUID.randomUUID().toString());
            chapter.put("title", t);
            chapter.putArray("blocks");
        }
        return root;
    }

    // ── Authoring ─────────────────────────────────────────────

    @Test
    void createsCourseAsDraftWithGeneratedSlug() {
        CourseResponse course = courseService.create(teacher, request("Algorithmes avancés"));

        assertThat(course.getStatus()).isEqualTo("DRAFT");
        assertThat(course.getSlug()).isEqualTo("algorithmes-avances");
        assertThat(course.getAuthorName()).isEqualTo("Ada Lovelace");
        assertThat(course.getViewCount()).isZero();
        assertThat(course.getPublishedAt()).isNull();
    }

    @Test
    void slugStripsAccentsAndDeduplicates() {
        String first = courseService.create(teacher, request("Mathématiques")).getSlug();
        String second = courseService.create(teacher, request("Mathématiques")).getSlug();

        assertThat(first).isEqualTo("mathematiques");
        assertThat(second)
                .as("a colliding title must not reuse the slug — it is a unique public URL")
                .isEqualTo("mathematiques-2");
    }

    @Test
    void studentsCannotAuthorCourses() {
        assertThatThrownBy(() -> courseService.create(student, request("Nope")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("teacher");
    }

    @Test
    void authorsCannotTouchEachOthersCourses() {
        CourseResponse mine = courseService.create(teacher, request("Privé"));

        User other = userRepository.save(User.builder()
                .email("other-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Grace").lastName("Hopper")
                .accountType(AccountType.TEACHER).build());

        assertThatThrownBy(() -> courseService.getOwned(mine.getId(), other.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("your own");
    }

    // ── Publishing ────────────────────────────────────────────

    @Test
    void publishingRequiresAtLeastOneChapter() {
        CourseRequest empty = request("Vide");
        empty.setContent(chaptersWith()); // {"chapters": []}

        CourseResponse course = courseService.create(teacher, empty);

        assertThatThrownBy(() -> courseService.publish(course.getId(), teacher.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("chapter");
    }

    @Test
    void publishThenUnpublishKeepsPublishedAt() {
        CourseResponse created = courseService.create(teacher, request("Réseaux"));

        CourseResponse published = courseService.publish(created.getId(), teacher.getId());
        assertThat(published.getStatus()).isEqualTo("PUBLISHED");
        assertThat(published.getPublishedAt()).isNotNull();

        CourseResponse unpublished = courseService.unpublish(created.getId(), teacher.getId());
        assertThat(unpublished.getStatus()).isEqualTo("DRAFT");
        assertThat(unpublished.getPublishedAt())
                .as("publishedAt records the first publication and should survive unpublishing")
                .isNotNull();
    }

    @Test
    void slugIsStableOncePublished() {
        CourseResponse created = courseService.create(teacher, request("Titre original"));
        courseService.publish(created.getId(), teacher.getId());

        CourseResponse renamed = courseService.update(
                created.getId(), teacher.getId(), request("Un titre complètement différent"));

        assertThat(renamed.getSlug())
                .as("changing the slug after publication would break shared links")
                .isEqualTo("titre-original");
    }

    @Test
    void slugFollowsTitleWhileStillADraft() {
        CourseResponse created = courseService.create(teacher, request("Brouillon"));

        CourseResponse renamed = courseService.update(
                created.getId(), teacher.getId(), request("Nom définitif"));

        assertThat(renamed.getSlug()).isEqualTo("nom-definitif");
    }

    // ── Public catalog ────────────────────────────────────────

    @Test
    void catalogShowsOnlyPublishedCourses() {
        courseService.create(teacher, request("Toujours brouillon"));
        CourseResponse published = courseService.create(teacher, request("Publié"));
        courseService.publish(published.getId(), teacher.getId());

        var catalog = courseService.listPublished(null, 50);

        assertThat(catalog).extracting("slug").contains("publie");
        assertThat(catalog).extracting("slug").doesNotContain("toujours-brouillon");
    }

    @Test
    void catalogFiltersByDomain() {
        CourseResponse c = courseService.create(teacher, request("Physique quantique"));
        courseService.publish(c.getId(), teacher.getId());

        assertThat(courseService.listPublished("Informatique", 50))
                .extracting("slug").contains("physique-quantique");
        assertThat(courseService.listPublished("Droit", 50))
                .extracting("slug").doesNotContain("physique-quantique");
    }

    @Test
    void readingBySlugIncrementsViewCount() {
        CourseResponse c = courseService.create(teacher, request("Compté"));
        courseService.publish(c.getId(), teacher.getId());

        CourseResponse first = courseService.getPublishedBySlug("compte");
        assertThat(first.getViewCount()).isEqualTo(1);

        courseService.getPublishedBySlug("compte");
        assertThat(courseRepository.findActiveById(c.getId()).orElseThrow().getViewCount())
                .isEqualTo(2);
    }

    @Test
    void draftsAreNotReachableBySlug() {
        courseService.create(teacher, request("Caché"));

        assertThatThrownBy(() -> courseService.getPublishedBySlug("cache"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void catalogLimitIsCapped() {
        assertThat(courseService.listPublished(null, 10_000))
                .as("an unbounded limit would let a guest pull the whole table")
                .hasSizeLessThanOrEqualTo(100);
    }

    // ── Soft delete ───────────────────────────────────────────

    @Test
    void deleteHidesCourseButRetainsRowForSync() {
        CourseResponse c = courseService.create(teacher, request("À supprimer"));
        courseService.publish(c.getId(), teacher.getId());

        courseService.delete(c.getId(), teacher.getId());

        assertThat(courseRepository.findActiveById(c.getId())).isEmpty();
        assertThat(courseService.listMine(teacher.getId())).extracting("slug")
                .doesNotContain("a-supprimer");
        assertThatThrownBy(() -> courseService.getPublishedBySlug("a-supprimer"))
                .isInstanceOf(ApiException.class);

        assertThat(courseRepository.findById(c.getId()))
                .as("the row must survive so the deletion can propagate on next sync")
                .isPresent()
                .get()
                .satisfies(row -> {
                    assertThat(row.isDeleted()).isTrue();
                    assertThat(row.getDeletedAt()).isNotNull();
                });
    }
}
