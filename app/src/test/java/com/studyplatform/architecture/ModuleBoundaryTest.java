package com.studyplatform.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Guards the module boundaries.
 *
 * <p>Maven already prevents {@code core-platform} from referencing feature code, since
 * the feature module simply is not on its compile classpath. These rules cover what a
 * classpath cannot: they fail the build with an explanation naming the offending class,
 * rather than a puzzling "cannot find symbol", and they keep working as further feature
 * modules are carved out of {@code app} — at which point sibling-to-sibling rules can
 * be added here without any other change.
 *
 * <p>The convention that makes this expressible: the shared kernel lives under
 * {@code com.studyplatform.core..}, everything else under {@code com.studyplatform..}.
 * Packages must never be split across modules, or a rule cannot tell the two apart.
 */
class ModuleBoundaryTest {

    private static final String CORE = "com.studyplatform.core..";
    private static final String AI = "com.studyplatform.ai..";
    private static final String JOBS = "com.studyplatform.jobs..";
    private static final String NOTIFICATIONS = "com.studyplatform.notifications..";
    private static final String GAMIFICATION = "com.studyplatform.gamification..";

    /** Peer features. None may depend on another. */
    private static final String[] FEATURES = {
            "com.studyplatform.study..",
            "com.studyplatform.assessment..",
            "com.studyplatform.groups..",
            "com.studyplatform.content..",
            "com.studyplatform.tournaments..",
            GAMIFICATION,
    };

    private final JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.studyplatform");

    @Test
    @DisplayName("the shared kernel does not depend on any feature module")
    void coreDoesNotDependOnFeatures() {
        // Must be one combined predicate, not two chained conditions: "com.studyplatform.."
        // also matches the kernel itself, and chained conditions are each evaluated over
        // all dependencies rather than the same one.
        ArchRule rule = noClasses()
                .that().resideInAPackage(CORE)
                .should().dependOnClassesThat(
                        resideInAPackage("com.studyplatform..")
                                .and(resideOutsideOfPackage(CORE))
                                .as("a feature module"))
                .because("""
                        core-platform is the shared kernel: every feature module depends \
                        on it, so a dependency back into a feature would make the two \
                        inseparable and stop anything above it being extracted. Publish a \
                        domain event instead — see UserEmailVerifiedEvent, which is how \
                        joining a group at email verification stays out of the kernel.""");

        rule.check(productionClasses);
    }

    @Test
    @DisplayName("ai-generation depends only on the shared kernel")
    void aiGenerationDependsOnlyOnCore() {
        dependsOnlyOnCore(AI, """
                every feature depends on ai-generation, so a dependency back into one \
                would make the LLM layer inseparable from the features it serves — and \
                it is the piece most likely to be swapped, cached, or rate-limited \
                independently""")
                .check(productionClasses);
    }

    @Test
    @DisplayName("jobs depends only on the shared kernel")
    void jobsDependsOnlyOnCore() {
        dependsOnlyOnCore(JOBS, """
                jobs is shared infrastructure that any feature may submit work to, so \
                reaching back into a feature would invert that and make the two \
                inseparable. A job records a result id and type, never a feature's \
                entity""")
                .check(productionClasses);
    }

    @Test
    @DisplayName("notifications depends only on the shared kernel")
    void notificationsDependsOnlyOnCore() {
        dependsOnlyOnCore(NOTIFICATIONS, """
                any module may raise a notification, so notifications must not depend on \
                any of them — which is why a notification holds a bare group id rather \
                than a StudyGroup association""")
                .check(productionClasses);
    }

    @Test
    @DisplayName("gamification depends only on the shared kernel")
    void gamificationDependsOnlyOnCore() {
        dependsOnlyOnCore(GAMIFICATION, """
                gamification reacts to every feature, so depending on one would couple it \
                to all of them. Activity arrives as LearningActivityEvent carrying the \
                topic name, which is why the XP ledger never needs to join study's \
                topics table""")
                .check(productionClasses);
    }

    @Test
    @DisplayName("no feature module reaches into another feature module")
    void featuresDoNotDependOnEachOther() {
        for (String feature : FEATURES) {
            noClasses()
                    .that().resideInAPackage(feature)
                    .should().dependOnClassesThat(
                            resideInAnyPackage(FEATURES)
                                    .and(resideOutsideOfPackage(feature))
                                    .as("another feature module"))
                    .because("""
                            features are peers: one reaching into another makes both \
                            unshippable alone. Go through the owning module's port — \
                            StudyGuideLookup, QuizAttemptLookup, GamificationLookup, \
                            StudyGroupLookup — or publish a domain event. Every one of \
                            these was a direct call once.""")
                    .check(productionClasses);
        }
    }

    /**
     * A module that everything else depends on must not depend on anything else in the
     * platform except the kernel.
     */
    private ArchRule dependsOnlyOnCore(String modulePackage, String reason) {
        return noClasses()
                .that().resideInAPackage(modulePackage)
                .should().dependOnClassesThat(
                        resideInAPackage("com.studyplatform..")
                                .and(resideOutsideOfPackage(CORE))
                                .and(resideOutsideOfPackage(modulePackage))
                                .as("another platform module"))
                .because(reason);
    }

    @Test
    @DisplayName("controllers are not called from services")
    void servicesDoNotDependOnControllers() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..service..")
                .should().dependOnClassesThat().resideInAPackage("..controller..")
                .because("the web layer is a delivery mechanism; business logic must not "
                        + "reach back into it");

        rule.check(productionClasses);
    }

    @Test
    @DisplayName("entities do not depend on services or controllers")
    void entitiesStayPassive() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..entity..")
                .should().dependOnClassesThat().resideInAnyPackage("..service..", "..controller..")
                .because("entities are persistence state, and pulling behaviour into them "
                        + "would drag the whole application graph into the data model");

        rule.check(productionClasses);
    }

    @Test
    @DisplayName("repositories are reached through services, not controllers")
    void controllersDoNotUseRepositoriesDirectly() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..controller..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .because("a controller reaching the database directly bypasses the "
                        + "authorisation and transaction rules that live in services");

        rule.check(productionClasses);
    }

    @Test
    @DisplayName("no feature code talks to a vendor AI SDK directly")
    void aiAccessGoesThroughTheAbstraction() {
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackage("com.studyplatform.ai..")
                .should().dependOnClassesThat().haveNameMatching(".*ClaudeClient")
                .because("""
                        every LLM call must route through AiService so it passes the \
                        four-level defensive JSON parser, and so a second provider can be \
                        added without touching feature code""");

        rule.check(productionClasses);
    }

    @Test
    @DisplayName("persistence is confined to entities and repositories")
    void jpaAnnotationsStayInThePersistenceLayer() {
        ArchRule rule = classes()
                .that().areAnnotatedWith("jakarta.persistence.Entity")
                .should().resideInAPackage("..entity..")
                .because("an entity declared outside the entity packages will be missed "
                        + "by the schema tooling that keeps migrations and mappings in step");

        rule.check(productionClasses);
    }
}
