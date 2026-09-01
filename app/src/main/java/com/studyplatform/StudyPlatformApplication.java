package com.studyplatform;

import com.studyplatform.ai.AiGenerationModule;
import com.studyplatform.assessment.AssessmentModule;
import com.studyplatform.content.ContentModule;
import com.studyplatform.core.CorePlatformModule;
import com.studyplatform.gamification.GamificationModule;
import com.studyplatform.groups.GroupsModule;
import com.studyplatform.jobs.JobsModule;
import com.studyplatform.notifications.NotificationsModule;
import com.studyplatform.study.StudyModule;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Assembles the platform from its modules.
 *
 * <p>The component scan is deliberately limited to {@code com.studyplatform.app} — this
 * class's own package would otherwise be {@code com.studyplatform}, which would swallow
 * every module and make the feature flags meaningless: a disabled module's beans would
 * be picked up by the blanket scan regardless of its condition.
 *
 * <p>So each module is imported explicitly, and each decides for itself whether to
 * register anything. Turning one off is a config change:
 *
 * <pre>
 * edunova.modules.content.enabled=false
 * </pre>
 *
 * <p>This list is also the dependency graph made visible: adding a module means adding
 * a line here, and there is exactly one place to look to see what a deployment contains.
 */
@SpringBootApplication(scanBasePackages = "com.studyplatform.app")
// The app module carries competitions and the teacher dashboard until they get modules
// of their own, so it registers its own persistence like any other module would.
@EntityScan("com.studyplatform.app.entity")
@EnableJpaRepositories("com.studyplatform.app.repository")
@Import({
        // Always present — everything else is built on them.
        CorePlatformModule.class,
        AiGenerationModule.class,

        // Shared infrastructure.
        JobsModule.class,
        NotificationsModule.class,

        // Features, each independently switchable.
        StudyModule.class,
        AssessmentModule.class,
        GroupsModule.class,
        ContentModule.class,
        GamificationModule.class,
})
@EnableAsync
@EnableScheduling
public class StudyPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(StudyPlatformApplication.class, args);
    }
}
