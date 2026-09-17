package com.studyplatform.content;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.content.dto.course.CourseSummaryResponse;
import com.studyplatform.content.entity.Course;
import com.studyplatform.content.repository.CourseRepository;
import com.studyplatform.content.service.CourseService;
import com.studyplatform.content.service.SeedContentLoader;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The seed library exists so a visitor who has not registered sees real material.
 * These check that it is installed, reachable without an account, and attributed —
 * the last being a licence condition rather than a nicety.
 */
class SeedContentTest extends AbstractIntegrationTest {

    @Autowired private SeedContentLoader loader;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseService courseService;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    @DisplayName("a fresh deployment comes up with a non-empty public catalogue")
    void libraryIsInstalledOnStartup() {
        assertThat(courseService.listPublished(null, 50))
                .as("an empty catalogue gives a visitor no reason to sign up")
                .isNotEmpty();
    }

    @Test
    @DisplayName("every seeded course names its source and licence")
    void seededCoursesAreAttributed() {
        var seeded = courseRepository.findAll().stream()
                .filter(course -> course.isSeed())
                .toList();

        assertThat(seeded).isNotEmpty();
        assertThat(seeded).allSatisfy(course -> {
            assertThat(course.getSourceName())
                    .as("CC BY requires naming the source — omitting it is a breach")
                    .isNotBlank();
            assertThat(course.getSourceUrl()).isNotBlank();
            assertThat(course.getLicence()).isNotBlank();
        });
    }

    @Test
    @DisplayName("seeding twice does not duplicate the library")
    void seedingIsIdempotent() {
        long before = courseRepository.findAll().stream().filter(c -> c.isSeed()).count();

        loader.load();
        loader.load();

        assertThat(courseRepository.findAll().stream().filter(c -> c.isSeed()).count())
                .as("the loader runs on every boot, so re-running must be harmless")
                .isEqualTo(before);
    }

    @Test
    @DisplayName("a visitor with no account can browse the library")
    void catalogueIsReachableWithoutSigningIn() throws Exception {
        mockMvc.perform(get("/api/public/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").exists());
    }

    @Test
    @DisplayName("a seeded course can be opened by slug without an account")
    void aSeededCourseCanBeRead() throws Exception {
        String slug = courseRepository.findAll().stream()
                .filter(course -> course.isSeed())
                .findFirst()
                .orElseThrow()
                .getSlug();

        mockMvc.perform(get("/api/public/courses/" + slug))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.chapters").isArray());
    }

    /**
     * Attribution has to reach the reader, not just the database row.
     *
     * <p>It did not, until guest mode was built: the columns had been stored since the
     * seed library landed and the entity's own javadoc said they existed "so the reader
     * displays them", but neither DTO exposed them — so no client could satisfy the
     * licence even if it wanted to. A row nobody can read is not attribution.
     */
    @Test
    @DisplayName("the reader receives the attribution the licence requires")
    void theApiCarriesAttribution() throws Exception {
        String slug = courseRepository.findAll().stream()
                .filter(course -> course.isSeed())
                .findFirst()
                .orElseThrow()
                .getSlug();

        mockMvc.perform(get("/api/public/courses/" + slug))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceName").isNotEmpty())
                .andExpect(jsonPath("$.sourceUrl").isNotEmpty())
                .andExpect(jsonPath("$.licence").isNotEmpty())
                .andExpect(jsonPath("$.seed").value(true));
    }

    @Test
    @DisplayName("catalogue cards name their source too")
    void theCatalogueCarriesTheSourceName() throws Exception {
        mockMvc.perform(get("/api/public/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceName").isNotEmpty());
    }

    /**
     * Breadth, not just presence.
     *
     * <p>A visitor arrives with one subject in mind. A library of three courses is
     * technically non-empty and still answers "nothing here for you" to almost everyone,
     * which is the same bad first impression an empty catalogue gives — so "is it
     * populated" is the wrong question to test. These thresholds are deliberately well
     * below what is shipped: they exist to catch a library that has quietly collapsed,
     * not to freeze its exact contents.
     */
    @Test
    @DisplayName("the library spans enough subjects and levels to find yourself in")
    void theLibraryIsBroad() {
        var published = courseService.listPublished(null, 200);

        assertThat(published)
                .as("a handful of courses answers 'nothing for you' to most visitors")
                .hasSizeGreaterThanOrEqualTo(20);

        assertThat(published).extracting(CourseSummaryResponse::getDomain).doesNotContainNull();
        assertThat(published).extracting(CourseSummaryResponse::getLevel).doesNotContainNull();

        assertThat(distinct(published, CourseSummaryResponse::getDomain))
                .as("one subject is a demo, not a library")
                .hasSizeGreaterThanOrEqualTo(8);

        assertThat(distinct(published, CourseSummaryResponse::getLevel))
                .as("collège, lycée and université are three different audiences")
                .hasSizeGreaterThanOrEqualTo(3);
    }

    private static List<String> distinct(
            List<CourseSummaryResponse> courses,
            java.util.function.Function<CourseSummaryResponse, String> field) {
        return courses.stream().map(field).filter(Objects::nonNull).distinct().toList();
    }

    /**
     * A course whose chapters did not survive the seed file looks, in the reader, like a
     * course that was never written — the page renders, with nothing on it.
     */
    @Test
    @DisplayName("every seeded course actually has chapters with content in them")
    void everySeededCourseHasReadableChapters() {
        var seeded = courseRepository.findAll().stream().filter(Course::isSeed).toList();

        assertThat(seeded).allSatisfy(course -> {
            JsonNode chapters = readContent(course).path("chapters");

            assertThat(chapters.isArray()).as("%s: chapters is not an array", course.getSlug()).isTrue();
            assertThat(chapters.size()).as("%s: too few chapters", course.getSlug())
                    .isGreaterThanOrEqualTo(2);

            for (JsonNode chapter : chapters) {
                assertThat(chapter.path("title").asText("")).isNotBlank();
                assertThat(chapter.path("blocks").size())
                        .as("%s/%s has no blocks", course.getSlug(), chapter.path("id").asText())
                        .isPositive();
            }
        });
    }

    /**
     * Picking a subject in the catalogue must return that subject and nothing else.
     *
     * <p>Cheap to check and easy to break: the filter is a string match on free text, so
     * a course seeded with a domain spelled differently — accent dropped, case changed —
     * becomes unreachable from the chip that should find it.
     */
    @Test
    @DisplayName("filtering by subject returns that subject, and every subject is reachable")
    void everyDomainIsReachableByItsOwnFilter() {
        var domains = distinct(courseService.listPublished(null, 200),
                CourseSummaryResponse::getDomain);

        assertThat(domains).isNotEmpty();
        assertThat(domains).allSatisfy(domain -> {
            var filtered = courseService.listPublished(domain, 200);
            assertThat(filtered).as("nothing found under '%s'", domain).isNotEmpty();
            assertThat(filtered).extracting(CourseSummaryResponse::getDomain).containsOnly(domain);
        });
    }

    private JsonNode readContent(Course course) {
        try {
            return objectMapper.readTree(course.getContent());
        } catch (Exception e) {
            throw new AssertionError("unreadable content on " + course.getSlug(), e);
        }
    }
}
