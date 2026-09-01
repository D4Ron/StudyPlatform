package com.studyplatform.architecture;

import com.studyplatform.content.service.CourseService;
import com.studyplatform.core.service.AuthService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves a feature can be switched off — the point of the whole modularisation.
 *
 * <p>{@code content} is the subject because nothing else consumes its port, so it is
 * genuinely removable. A module whose port an enabled module uses cannot be disabled;
 * startup fails loudly with the missing bean, which is the correct outcome rather than
 * a half-working deployment.
 *
 * <p>This boots a second application context with different properties, so it is slower
 * than the rest of the suite. That is the cost of actually demonstrating the claim
 * rather than asserting it in a comment.
 */
@TestPropertySource(properties = "edunova.modules.content.enabled=false")
class DisabledModuleTest extends AbstractIntegrationTest {

    @Autowired private ApplicationContext context;
    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("a disabled module contributes no beans")
    void disabledModuleIsAbsent() {
        assertThatThrownBy(() -> context.getBean(CourseService.class))
                .as("content is off, so none of its beans should exist")
                .isInstanceOf(NoSuchBeanDefinitionException.class);
    }

    @Test
    @DisplayName("a disabled module contributes no endpoints")
    void disabledModuleServesNothing() throws Exception {
        mockMvc.perform(get("/api/public/courses"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the rest of the platform is unaffected")
    void everythingElseStillStarts() {
        assertThat(context.getBean(AuthService.class))
                .as("disabling one feature must not take the platform with it")
                .isNotNull();

        assertThat(context.getBeanNamesForType(
                com.studyplatform.core.spi.StudyGroupLookup.class))
                .as("other modules' ports are still published")
                .isNotEmpty();
    }

    @Test
    @DisplayName("a disabled module's tables are simply unused")
    void schemaStillValidates() {
        // Reaching this point means Hibernate validated the mappings with content's
        // entities absent: migrations own the schema, so leftover tables are inert
        // rather than a startup failure.
        assertThat(context.containsBean("entityManagerFactory")).isTrue();
    }
}
