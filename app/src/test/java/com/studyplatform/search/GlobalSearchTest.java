package com.studyplatform.search;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.service.SearchService;
import com.studyplatform.core.spi.SearchProvider;
import com.studyplatform.core.spi.SearchTerms;
import com.studyplatform.study.entity.Note;
import com.studyplatform.study.repository.NoteRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Global search, and mostly the part that matters: what it refuses to return.
 *
 * <p>Search reads across every module, so a scoping mistake here does not look like a
 * bug — it looks like unusually good search results. Nothing above the providers filters
 * by user, deliberately, so these tests are what holds that contract.
 */
class GlobalSearchTest extends AbstractIntegrationTest {

    @Autowired private SearchService searchService;
    @Autowired private UserRepository userRepository;
    @Autowired private NoteRepository noteRepository;

    private User owner;
    private User stranger;

    @BeforeEach
    void setUp() {
        owner = save("owner");
        stranger = save("stranger");
    }

    private User save(String prefix) {
        return userRepository.save(User.builder()
                .email(prefix + "-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Test").lastName(prefix)
                .accountType(AccountType.STUDENT).emailVerified(true).build());
    }

    private Note note(User author, String title, String content) {
        return noteRepository.save(Note.builder()
                .author(author)
                .title(title)
                .content(content)
                .sharedWithGroup(false)
                .deleted(false)
                .updatedAt(Instant.now())
                .build());
    }

    @Test
    @DisplayName("finds the user's own note by a word in its title")
    void findsOwnNote() {
        note(owner, "Photosynthèse", "La lumière, l'eau et le dioxyde de carbone.");

        List<SearchProvider.SearchHit> hits =
                searchService.search(owner.getId(), "photosynth", List.of(), 20).hits();

        assertThat(hits).extracting(SearchProvider.SearchHit::title)
                .contains("Photosynthèse");
    }

    @Test
    @DisplayName("finds a note by its body, not only its title")
    void findsByBody() {
        note(owner, "Chapitre 3", "Le théorème de Pythagore relie les côtés.");

        List<SearchProvider.SearchHit> hits =
                searchService.search(owner.getId(), "pythagore", List.of(), 20).hits();

        assertThat(hits).extracting(SearchProvider.SearchHit::title).contains("Chapitre 3");
    }

    @Test
    @DisplayName("never returns another user's note")
    void doesNotLeakAcrossUsers() {
        note(stranger, "Notes privées de quelqu'un d'autre", "confidentiel");

        List<SearchProvider.SearchHit> hits =
                searchService.search(owner.getId(), "confidentiel", List.of(), 20).hits();

        assertThat(hits).isEmpty();
    }

    @Test
    @DisplayName("a deleted note is a tombstone and stays out of results")
    void skipsTombstones() {
        Note deleted = note(owner, "Ancienne note", "supprimée mais synchronisée");
        deleted.setDeleted(true);
        noteRepository.save(deleted);

        List<SearchProvider.SearchHit> hits =
                searchService.search(owner.getId(), "supprimée", List.of(), 20).hits();

        assertThat(hits).isEmpty();
    }

    @Test
    @DisplayName("a title match outranks a body match")
    void titleBeatsBody() {
        note(owner, "Mentionne algèbre en passant", "sujet sans rapport");
        note(owner, "Algèbre", "les fondations");

        List<SearchProvider.SearchHit> hits =
                searchService.search(owner.getId(), "algèbre", List.of(), 20).hits();

        assertThat(hits).hasSizeGreaterThanOrEqualTo(2);
        assertThat(hits.get(0).title()).isEqualTo("Algèbre");
    }

    @Test
    @DisplayName("a one-character query is refused rather than matching the database")
    void tooShortIsRefused() {
        note(owner, "Algèbre", "les fondations");

        assertThat(searchService.search(owner.getId(), "a", List.of(), 20).hits()).isEmpty();
        assertThat(searchService.search(owner.getId(), " ", List.of(), 20).hits()).isEmpty();
        assertThat(searchService.search(owner.getId(), null, List.of(), 20).hits()).isEmpty();
    }

    @Test
    @DisplayName("a kind filter restricts which providers run")
    void kindFilterApplies() {
        note(owner, "Révision", "notes de révision");

        assertThat(searchService.search(owner.getId(), "révision", List.of("note"), 20).hits())
                .isNotEmpty();
        assertThat(searchService.search(owner.getId(), "révision", List.of("course"), 20).hits())
                .isEmpty();
    }

    @Test
    @DisplayName("a wildcard in the query is matched literally, not as a wildcard")
    void wildcardsAreEscaped() {
        note(owner, "Objectif 100%", "atteint");
        note(owner, "Autre chose entièrement", "sans rapport");

        List<SearchProvider.SearchHit> hits =
                searchService.search(owner.getId(), "100%", List.of(), 20).hits();

        // "%" unescaped would make this pattern match every row.
        assertThat(hits).extracting(SearchProvider.SearchHit::title)
                .containsExactly("Objectif 100%");
    }

    @Test
    @DisplayName("counts report the total per kind, not the truncated page")
    void countsSurviveTruncation() {
        for (int i = 0; i < 4; i++) {
            note(owner, "Biologie " + i, "cellules");
        }

        SearchService.SearchResults results =
                searchService.search(owner.getId(), "biologie", List.of(), 2);

        assertThat(results.hits()).hasSize(2);
        assertThat(results.countsByKind().get("note")).isEqualTo(4L);
    }

    @Test
    @DisplayName("every registered provider names a kind")
    void providersDeclareKinds() {
        assertThat(searchService.availableKinds())
                .contains("note", "guide", "quiz", "course", "group")
                .doesNotContainNull();
    }

    @Test
    @DisplayName("the LIKE pattern escapes wildcards and its own escape character")
    void likeEscaping() {
        assertThat(SearchTerms.like("100%")).isEqualTo("%100!%%");
        assertThat(SearchTerms.like("a_b")).isEqualTo("%a!_b%");
        assertThat(SearchTerms.like("hi!")).isEqualTo("%hi!!%");
    }
}
