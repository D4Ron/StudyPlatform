package com.studyplatform.content;

import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cover photos of the seed library: served to anyone, and nothing else through the same door. */
class SeedCoverTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("a seed course carries a cover, and the cover is served without signing in")
    void seedCoursesHaveCovers() throws Exception {
        mockMvc.perform(get("/api/public/courses/bases-de-la-programmation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverImageUrl").value("/api/public/course-covers/bases-de-la-programmation.jpg"));

        mockMvc.perform(get("/api/public/course-covers/bases-de-la-programmation.jpg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));
    }

    @Test
    @DisplayName("an unknown or malformed name is a 404, never a file from elsewhere")
    void onlyCovers() throws Exception {
        mockMvc.perform(get("/api/public/course-covers/n-existe-pas.jpg")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/course-covers/..%2Fcourses.jpg")).andExpect(status().is(startsWith4xx()));
    }

    private static org.hamcrest.Matcher<Integer> startsWith4xx() {
        return org.hamcrest.Matchers.allOf(
                org.hamcrest.Matchers.greaterThanOrEqualTo(400), org.hamcrest.Matchers.lessThan(500));
    }
}
