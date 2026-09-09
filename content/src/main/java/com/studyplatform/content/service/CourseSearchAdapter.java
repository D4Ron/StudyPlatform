package com.studyplatform.content.service;

import com.studyplatform.content.entity.Course;
import com.studyplatform.content.enums.CourseStatus;
import com.studyplatform.content.repository.CourseRepository;
import com.studyplatform.core.spi.SearchProvider;
import com.studyplatform.core.spi.SearchTerms;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * The published catalogue, as search results.
 *
 * <p>The one provider that ignores {@code userId}, and the only one entitled to: the
 * catalogue is public by design, so every signed-in user may find every published
 * course. What keeps drafts and soft-deleted rows out is the status filter in the query
 * — this provider has no other protection, which is why that filter must not be
 * loosened.
 *
 * <p>Routes point at the slug rather than the id, because that is what the reader
 * screens take on both clients.
 */
@Service
@RequiredArgsConstructor
public class CourseSearchAdapter implements SearchProvider {

    private final CourseRepository courseRepository;

    @Override
    public String kind() {
        return "course";
    }

    @Override
    @Transactional(readOnly = true)
    public List<SearchHit> search(UUID userId, String query, int limit) {
        List<Course> found = courseRepository.search(
                CourseStatus.PUBLISHED, SearchTerms.like(query), PageRequest.of(0, limit));

        return found.stream()
                .map(c -> new SearchHit(
                        kind(),
                        c.getId(),
                        c.getTitle(),
                        SearchTerms.snippet(c.getSummary(), query),
                        "/cours/" + c.getSlug(),
                        SearchTerms.score(c.getTitle(), query)))
                .toList();
    }
}
