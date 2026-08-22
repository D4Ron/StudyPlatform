package com.studyplatform.controller;

import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The public surface is the only unauthenticated part of the API, so its access rules
 * are worth asserting explicitly rather than trusting the security config by eye.
 */
class PublicCourseApiTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void catalogIsReachableWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/public/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void unknownSlugIsNotFoundRatherThanUnauthorized() throws Exception {
        mockMvc.perform(get("/api/public/courses/does-not-exist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void authoringEndpointsStillRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/courses/mine"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/courses"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicSurfaceRejectsWrites() throws Exception {
        // Only GET is permitted on /api/public/**; a POST must not slip through.
        mockMvc.perform(post("/api/public/courses"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mediaEndpointRefusesPathTraversal() throws Exception {
        mockMvc.perform(get("/api/public/media/../../application.properties"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void mediaEndpointRefusesKeysOutsideTheMediaPrefix() throws Exception {
        // Documents live under users/{id}/documents/ — this endpoint must never serve them.
        mockMvc.perform(get("/api/public/media/users/some-user/documents/private.pdf"))
                .andExpect(status().isNotFound());
    }
}
