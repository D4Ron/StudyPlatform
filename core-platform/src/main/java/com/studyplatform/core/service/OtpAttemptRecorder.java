package com.studyplatform.core.service;

import com.studyplatform.core.repository.EmailOtpRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Records failed verification attempts in their own committed transaction.
 *
 * <p>This exists because of a subtle and serious bug: {@code OtpService.verify} runs in
 * a transaction and signals a bad code by throwing, which rolls that transaction back —
 * taking the attempt counter with it. The limit therefore never advanced, and a
 * six-digit code could be guessed indefinitely.
 *
 * <p>{@code REQUIRES_NEW} on a separate bean is what makes the counter survive: a new
 * transaction commits independently of the caller's rollback, and it must be a
 * different bean because Spring only applies propagation to calls arriving through the
 * proxy.
 */
@Service
@RequiredArgsConstructor
public class OtpAttemptRecorder {

    private final EmailOtpRepository otpRepository;

    /** Increments the attempt counter and commits, even if the caller then rolls back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID otpId) {
        otpRepository.findById(otpId).ifPresent(otp -> {
            otp.setAttempts(otp.getAttempts() + 1);
            otpRepository.save(otp);
        });
    }

    /** Burns a code and commits, even if the caller then rolls back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void consume(UUID otpId) {
        otpRepository.findById(otpId).ifPresent(otp -> {
            otp.setConsumedAt(Instant.now());
            otpRepository.save(otp);
        });
    }
}
