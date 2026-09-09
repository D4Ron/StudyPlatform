package com.studyplatform.groups.service;

import com.studyplatform.core.spi.SearchProvider;
import com.studyplatform.core.spi.SearchTerms;
import com.studyplatform.groups.entity.StudyGroup;
import com.studyplatform.groups.repository.StudyGroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * The user's own study groups, as search results.
 *
 * <p>Only groups they belong to. The membership check is in the query rather than
 * applied afterwards — see {@code StudyGroupRepository.search} — because search must not
 * become a directory of every group on the platform.
 */
@Service
@RequiredArgsConstructor
public class GroupSearchAdapter implements SearchProvider {

    private final StudyGroupRepository groupRepository;

    @Override
    public String kind() {
        return "group";
    }

    @Override
    @Transactional(readOnly = true)
    public List<SearchHit> search(UUID userId, String query, int limit) {
        List<StudyGroup> found = groupRepository.search(
                userId, SearchTerms.like(query), PageRequest.of(0, limit));

        return found.stream()
                .map(g -> new SearchHit(
                        kind(),
                        g.getId(),
                        g.getName(),
                        SearchTerms.snippet(g.getDescription(), query),
                        "/groups/" + g.getId(),
                        SearchTerms.score(g.getName(), query)))
                .toList();
    }
}
