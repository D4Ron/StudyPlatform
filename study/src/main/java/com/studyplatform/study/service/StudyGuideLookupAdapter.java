package com.studyplatform.study.service;

import com.studyplatform.core.spi.StudyGuideLookup;
import com.studyplatform.study.entity.StudyGuide;
import com.studyplatform.study.repository.StudyGuideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Study's implementation of its own published surface.
 *
 * <p>Kept separate from {@link GuideService} on purpose: that class serves study's own
 * HTTP endpoints and returns study's DTOs, whereas this exists solely to answer other
 * modules in terms the kernel defines. Keeping them apart makes it obvious which
 * methods are internal and which are contract.
 */
@Service
@RequiredArgsConstructor
public class StudyGuideLookupAdapter implements StudyGuideLookup {

    private final StudyGuideRepository guideRepository;

    @Override
    public long countForUser(UUID userId) {
        return guideRepository.countByUserId(userId);
    }

    /**
     * Transactional because the guide's topic is a lazy association and this maps it
     * into a detached snapshot — the caller has no session to fault it in with.
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<GuideSnapshot> find(UUID guideId) {
        return guideRepository.findById(guideId).map(this::toSnapshot);
    }

    private GuideSnapshot toSnapshot(StudyGuide guide) {
        return new GuideSnapshot(
                guide.getId(),
                guide.getUser().getId(),
                guide.getTopic() != null ? guide.getTopic().getId() : null,
                guide.getTopic() != null ? guide.getTopic().getName() : null,
                guide.getTitle(),
                guide.getContent(),
                guide.getExpertiseLevel());
    }
}
