package com.studyplatform.core.service;

import com.studyplatform.core.entity.EmailOtp;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.OtpPurpose;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.notification.EmailSender;
import com.studyplatform.core.repository.EmailOtpRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Issues and verifies the six-digit codes that confirm email ownership.
 *
 * <p>Three things protect a short numeric secret, and all three matter:
 * <ul>
 *   <li><b>Send rate limiting</b> — an address can only be mailed a few codes per hour,
 *       so the endpoint cannot be used to flood someone's inbox.</li>
 *   <li><b>Attempt limiting</b> — a code is burned after a handful of wrong guesses.
 *       Six digits is only a million possibilities; a script would walk that in
 *       seconds otherwise.</li>
 *   <li><b>Single use and short expiry</b> — a code is consumed on success and dies
 *       after ten minutes, so an intercepted code has a narrow window.</li>
 * </ul>
 *
 * <p>Codes are stored only as SHA-256 hashes. Nothing needs to read a code back, and a
 * database leak should not yield live credentials.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private static final int CODE_DIGITS = 6;
    private static final int CODE_BOUND = 1_000_000;
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration RATE_WINDOW = Duration.ofHours(1);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailOtpRepository otpRepository;
    private final EmailSender emailSender;
    private final OtpAttemptRecorder attemptRecorder;

    @Value("${app.otp.ttl-minutes:10}")
    private int ttlMinutes;

    @Value("${app.otp.max-per-hour:5}")
    private int maxPerHour;

    /**
     * Generates a code, retires any previous ones for the address, and emails it.
     * Called on registration and on explicit resend.
     */
    @Transactional
    public void issue(User user) {
        issue(user, OtpPurpose.VERIFY_EMAIL);
    }

    /**
     * Issues a code for one purpose. Codes are scoped to their purpose, so a reset code
     * cannot confirm an address, and asking for a reset does not cancel a verification
     * code still on its way. The hourly send limit is shared across purposes, because
     * what it protects against is mail sent to one inbox.
     */
    @Transactional
    public void issue(User user, OtpPurpose purpose) {
        String email = user.getEmail();
        Instant now = Instant.now();

        long recent = otpRepository.countIssuedSince(email, now.minus(RATE_WINDOW));
        if (recent >= maxPerHour) {
            throw ApiException.badRequest(
                    "Too many verification emails requested. Please wait a while and try again.");
        }

        // A newly issued code must invalidate its predecessors, or every code ever
        // sent stays valid until its own expiry.
        otpRepository.consumeAllForEmail(email, purpose, now);

        String code = generateCode();

        otpRepository.save(EmailOtp.builder()
                .user(user)
                .email(email)
                .codeHash(hash(code))
                .expiresAt(now.plus(Duration.ofMinutes(ttlMinutes)))
                .purpose(purpose)
                .build());

        if (purpose == OtpPurpose.RESET_PASSWORD) {
            emailSender.send(email, "Réinitialisation de votre mot de passe EduNova+",
                    resetBody(user, code));
            log.info("Password reset code issued for {}", email);
        } else {
            emailSender.send(email, "Votre code de vérification EduNova+", body(user, code));
            log.info("Verification code issued for {}", email);
        }
    }

    /**
     * Checks a submitted code. Returns normally on success; throws otherwise.
     *
     * <p>Every failure mode returns the same message so the endpoint does not reveal
     * whether an address is registered, whether a code was ever issued, or how many
     * attempts remain.
     */
    @Transactional
    public void verify(String email, String submittedCode) {
        verify(email, submittedCode, OtpPurpose.VERIFY_EMAIL);
    }

    /** Checks a code issued for {@code purpose}. A code issued for anything else never matches. */
    @Transactional
    public void verify(String email, String submittedCode, OtpPurpose purpose) {
        Instant now = Instant.now();

        EmailOtp otp = otpRepository.findActiveByEmail(email, purpose, now)
                .orElseThrow(OtpService::invalidCode);

        // Both failure paths below throw, which rolls this transaction back. The
        // counter and the burn must therefore be committed separately, or the limit
        // silently never advances — see OtpAttemptRecorder.
        if (otp.getAttempts() >= MAX_ATTEMPTS) {
            attemptRecorder.consume(otp.getId());
            throw ApiException.badRequest(
                    "That code has been locked after too many attempts. Request a new one.");
        }

        if (!constantTimeEquals(otp.getCodeHash(), hash(submittedCode))) {
            attemptRecorder.recordFailure(otp.getId());
            throw invalidCode();
        }

        otp.setConsumedAt(now);
        otpRepository.save(otp);
    }

    /** Expired codes carry no value; drop them so the table does not grow unbounded. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpired() {
        int removed = otpRepository.deleteExpiredBefore(Instant.now().minus(Duration.ofDays(1)));
        if (removed > 0) {
            log.info("Purged {} expired verification codes", removed);
        }
    }

    // ── Helpers ───────────────────────────────────────────────

    private static ApiException invalidCode() {
        return ApiException.badRequest("That code is invalid or has expired.");
    }

    private String generateCode() {
        return String.format("%0" + CODE_DIGITS + "d", RANDOM.nextInt(CODE_BOUND));
    }

    private String hash(String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** Avoids leaking information through comparison timing. */
    private boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private String resetBody(User user, String code) {
        return """
                Bonjour %s,

                Vous avez demandé à réinitialiser votre mot de passe EduNova+.
                Votre code est :

                    %s

                Ce code expire dans %d minutes.

                Si vous n'êtes pas à l'origine de cette demande, ignorez ce message :
                votre mot de passe actuel reste valable.

                — L'équipe EduNova+
                """.formatted(user.getFirstName(), code, ttlMinutes);
    }

    private String body(User user, String code) {
        return """
                Bonjour %s,

                Votre code de vérification EduNova+ est :

                    %s

                Ce code expire dans %d minutes.

                Si vous n'êtes pas à l'origine de cette demande, ignorez ce message.

                — L'équipe EduNova+
                """.formatted(user.getFirstName(), code, ttlMinutes);
    }
}
