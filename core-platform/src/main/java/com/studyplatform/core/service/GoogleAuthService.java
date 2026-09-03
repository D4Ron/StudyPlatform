package com.studyplatform.core.service;

import com.studyplatform.core.dto.auth.AuthResponse;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.event.UserEmailVerifiedEvent;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.GoogleTokenVerifier;
import com.studyplatform.core.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Signing in with Google.
 *
 * <p>The client obtains an ID token from Google and posts it here; this exchanges it for
 * the platform's own tokens. The Google token is never stored and never used again — it
 * proves who the person is once, and everything afterwards runs on our own session, so
 * one identity provider does not become a dependency of every subsequent request.
 *
 * <p>Google sign-in also skips OTP entirely, which is correct rather than a shortcut:
 * the OTP exists to prove the person controls the address, and Google has already done
 * that. Emailing them a code to confirm an address Google just confirmed would be
 * ceremony.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GoogleAuthService {

    private final GoogleTokenVerifier verifier;
    private final UserRepository userRepository;
    private final JwtTokenProvider tokenProvider;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public AuthResponse signIn(String idToken, String groupInviteCode) {
        if (!verifier.isConfigured()) {
            throw ApiException.badRequest(
                    "Google sign-in is not set up on this server yet. Please use your email and password.");
        }

        GoogleTokenVerifier.GoogleIdentity identity = verifier.verify(idToken);

        if (!identity.emailVerified()) {
            // An unverified address on a Google profile is just a string the account
            // holder typed. Accepting it would let anyone claim any email here.
            throw ApiException.unauthorized(
                    "Google has not verified that email address, so we can't use it to sign you in.");
        }

        // The stable id first. A returning user is recognised by Google's `sub`, which
        // never changes, rather than by their email, which can.
        Optional<User> bySubject = userRepository.findByGoogleSubject(identity.subject());
        if (bySubject.isPresent()) {
            return session(bySubject.get(), false);
        }

        Optional<User> byEmail = userRepository.findByEmail(identity.email());
        if (byEmail.isPresent()) {
            return session(link(byEmail.get(), identity, groupInviteCode), false);
        }

        return session(create(identity, groupInviteCode), true);
    }

    /**
     * Attaches Google to an account that already exists.
     *
     * <p>Safe only because the caller has established that Google verified the address:
     * without that check this would be an account takeover — sign up to Google with
     * somebody else's email as an unverified alias, and walk into their account here.
     *
     * <p>Also marks the address verified. Someone who registered with a password and
     * never confirmed the emailed code has now confirmed the same address by a stronger
     * route, and should not be asked again.
     */
    private User link(User user, GoogleTokenVerifier.GoogleIdentity identity, String inviteCode) {
        user.setGoogleSubject(identity.subject());

        boolean wasUnverified = !user.isEmailVerified();
        if (wasUnverified) {
            user.setEmailVerified(true);
        }

        User saved = userRepository.save(user);
        log.info("Linked Google to existing account {}", saved.getEmail());

        if (wasUnverified) {
            // The same announcement registration makes, so a pending group invite is
            // still applied for someone who finishes signing up through Google instead.
            eventPublisher.publishEvent(new UserEmailVerifiedEvent(saved.getId(), inviteCode));
        }
        return saved;
    }

    private User create(GoogleTokenVerifier.GoogleIdentity identity, String inviteCode) {
        User user = userRepository.save(User.builder()
                .email(identity.email())
                .firstName(orFallback(identity.firstName(), "Student"))
                .lastName(orFallback(identity.lastName(), ""))
                // No password, and no sentinel pretending otherwise. `login` reads this
                // and tells the person to use the Google button rather than failing with
                // "invalid email or password" for a password that never existed.
                .passwordHash(null)
                .googleSubject(identity.subject())
                .accountType(AccountType.STUDENT)
                .emailVerified(true)
                .build());

        log.info("New account via Google: {}", user.getEmail());
        eventPublisher.publishEvent(new UserEmailVerifiedEvent(user.getId(), inviteCode));
        return user;
    }

    private String orFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private AuthResponse session(User user, boolean created) {
        if (created) {
            log.info("Google sign-in created a session for a new user");
        }
        return AuthResponse.builder()
                .accessToken(tokenProvider.generateAccessToken(user.getId(), user.getEmail()))
                .refreshToken(tokenProvider.generateRefreshToken(user.getId(), user.getEmail()))
                .userId(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .accountType(user.getAccountType())
                .build();
    }
}
