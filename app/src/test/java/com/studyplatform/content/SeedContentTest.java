package com.studyplatform.content;

import com.studyplatform.content.repository.CourseRepository;
import com.studyplatform.content.service.CourseService;
import com.studyplatform.content.service.SeedContentLoader;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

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
}
