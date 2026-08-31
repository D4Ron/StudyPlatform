package com.studyplatform.assessment.service;

import com.studyplatform.core.spi.QuizAttemptLookup;
import com.studyplatform.assessment.repository.QuizAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

/** Assessment's implementation of its own published surface. */
@Service
@RequiredArgsConstructor
public class QuizAttemptLookupAdapter implements QuizAttemptLookup {

    private final QuizAttemptRepository attemptRepository;

    @Override
    public long countForUser(UUID userId) {
        return attemptRepository.countByUserId(userId);
    }

    @Override
    public Double averageScoreForUser(UUID userId) {
        return attemptRepository.findAverageScoreByUserId(userId);
    }
}
