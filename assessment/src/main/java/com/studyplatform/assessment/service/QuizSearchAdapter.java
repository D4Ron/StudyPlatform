package com.studyplatform.assessment.service;

import com.studyplatform.assessment.entity.Quiz;
import com.studyplatform.assessment.repository.QuizRepository;
import com.studyplatform.core.spi.SearchProvider;
import com.studyplatform.core.spi.SearchTerms;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Assessment's quizzes, as search results. */
@Service
@RequiredArgsConstructor
public class QuizSearchAdapter implements SearchProvider {

    private final QuizRepository quizRepository;

    @Override
    public String kind() {
        return "quiz";
    }

    @Override
    @Transactional(readOnly = true)
    public List<SearchHit> search(UUID userId, String query, int limit) {
        List<Quiz> found = quizRepository.search(
                userId, SearchTerms.like(query), PageRequest.of(0, limit));

        return found.stream()
                .map(q -> new SearchHit(
                        kind(),
                        q.getId(),
                        q.getTitle(),
                        // The topic, not the questions: a snippet drawn from the question
                        // JSON would leak answers to someone who has not taken the quiz.
                        q.getTopic(),
                        "/quizzes/" + q.getId(),
                        SearchTerms.score(q.getTitle(), query)))
                .toList();
    }
}
