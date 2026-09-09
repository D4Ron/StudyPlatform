package com.studyplatform.study.service;

import com.studyplatform.core.spi.SearchProvider;
import com.studyplatform.core.spi.SearchTerms;
import com.studyplatform.study.entity.Note;
import com.studyplatform.study.entity.StudyGuide;
import com.studyplatform.study.repository.NoteRepository;
import com.studyplatform.study.repository.StudyGuideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Study's guides and notes, as search results.
 *
 * <p>Two providers rather than one returning both kinds: the caller filters by kind, and
 * a single provider would have to split its limit between guides and notes with no
 * principled way to choose the ratio.
 */
public final class StudySearchAdapter {

    private StudySearchAdapter() {
    }

    @Service
    @RequiredArgsConstructor
    public static class Guides implements SearchProvider {

        private final StudyGuideRepository guideRepository;

        @Override
        public String kind() {
            return "guide";
        }

        @Override
        @Transactional(readOnly = true)
        public List<SearchHit> search(UUID userId, String query, int limit) {
            List<StudyGuide> found = guideRepository.search(
                    userId, SearchTerms.like(query), PageRequest.of(0, limit));

            return found.stream()
                    .map(g -> new SearchHit(
                            kind(),
                            g.getId(),
                            g.getTitle(),
                            // The concept, not the body: a guide's content is jsonb, and
                            // a snippet cut from it would be braces and quotes.
                            g.getSpecificConcept(),
                            "/guides/" + g.getId(),
                            SearchTerms.score(g.getTitle(), query)))
                    .toList();
        }
    }

    @Service
    @RequiredArgsConstructor
    public static class Notes implements SearchProvider {

        private final NoteRepository noteRepository;

        @Override
        public String kind() {
            return "note";
        }

        @Override
        @Transactional(readOnly = true)
        public List<SearchHit> search(UUID userId, String query, int limit) {
            List<Note> found = noteRepository.search(
                    userId, SearchTerms.like(query), PageRequest.of(0, limit));

            return found.stream()
                    .map(n -> new SearchHit(
                            kind(),
                            n.getId(),
                            n.getTitle(),
                            SearchTerms.snippet(n.getContent(), query),
                            "/notes/" + n.getId(),
                            SearchTerms.score(n.getTitle(), query)))
                    .toList();
        }
    }
}
