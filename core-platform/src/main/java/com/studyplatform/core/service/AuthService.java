package com.studyplatform.core.service;

import com.studyplatform.core.dto.auth.*;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.OtpPurpose;
import com.studyplatform.core.event.UserEmailVerifiedEvent;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import com.studyplatform.core.security.SessionValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final AuthenticationManager authenticationManager;
    private final OtpService otpService;
    private final ApplicationEventPublisher eventPublisher;
    private final SessionValidator sessions;

    /**
     * Creates an <em>unverified</em> account and emails a confirmation code.
     *
     * <p>No session is issued here — {@link #verifyOtp} is what logs the user in. That
     * ordering is the point of verification: without it, an account registered against
     * someone else's address would be usable before the owner ever saw the email.
     */
    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase().trim();

        userRepository.findByEmail(email).ifPresent(existing -> {
            // An unverified account is a half-finished registration, not a conflict —
            // let the user resume it rather than locking them out of their own address.
            if (existing.isEmailVerified()) {
                throw ApiException.conflict("An account with this email already exists");
            }
        });

        User user = userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.save(buildUser(request, email)));

        otpService.issue(user);

        return RegistrationResponse.builder()
                .email(user.getEmail())
                .accountType(user.getAccountType())
                .requiresVerification(true)
                .message("We sent a 6-digit code to " + user.getEmail() + ".")
                .build();
    }

    /**
     * Confirms the emailed code, marks the account verified, and establishes the
     * session. Any group invite code from registration is applied here, so an
     * unverified account never shows up in someone else's group.
     */
    @Transactional
    public AuthResponse verifyOtp(VerifyOtpRequest request) {
        String email = request.getEmail().toLowerCase().trim();

        otpService.verify(email, request.getCode());

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.badRequest("That code is invalid or has expired."));

        if (!user.isEmailVerified()) {
            user.setEmailVerified(true);
            user = userRepository.save(user);
            log.info("Email verified for {}", user.getEmail());
        }

        // Announced rather than acted on: the groups feature listens and performs the
        // join. core-platform must not call into a feature module, or nothing above it
        // could ever be extracted.
        eventPublisher.publishEvent(
                new UserEmailVerifiedEvent(user.getId(), request.getGroupInviteCode()));

        return buildAuthResponse(user);
    }

    /**
     * Re-sends a code. Responds identically whether or not the address has a pending
     * registration, so this cannot be used to discover which emails are registered.
     */
    @Transactional
    public void resendOtp(ResendOtpRequest request) {
        String email = request.getEmail().toLowerCase().trim();

        userRepository.findByEmail(email)
                .filter(user -> !user.isEmailVerified())
                .ifPresentOrElse(
                        otpService::issue,
                        () -> log.info("Resend requested for {} — no pending registration", email));
    }

    private User buildUser(RegisterRequest request, String email) {
        User user = User.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .accountType(request.getAccountType())
                .educationLevel(request.getEducationLevel())
                .registrationMode(request.getRegistrationMode())
                .preferenceDomains(
                        request.getPreferenceDomains() != null
                                ? String.join(",", request.getPreferenceDomains())
                                : null)
                .monitoredFolder(request.getMonitoredFolder())
                .objectives(request.getObjectives())
                .emailVerified(false)
                .build();

        log.info("New (unverified) registration: {} ({})", email, request.getAccountType());
        return user;
    }


    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail().toLowerCase().trim(),
                            request.getPassword()));
        } catch (BadCredentialsException e) {
            throw ApiException.unauthorized("Invalid email or password");
        }

        User user = userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));

        if (user.getPasswordHash() == null) {
            // Authentication has already failed above, since there is nothing to match
            // against. Saying why turns a dead end into an instruction — and it leaks
            // nothing, because the person has just proven they know this address exists
            // by reaching this branch only for an account that does.
            throw ApiException.badRequest(
                    "This account was created with Google. Use the Google button to sign in.");
        }

        if (!user.isEmailVerified()) {
            // Credentials were correct, so re-send rather than stranding the user, and
            // say so plainly — at this point they have already proven the account is theirs.
            otpService.issue(user);
            throw ApiException.forbidden(
                    "Please confirm your email first. We've sent you a new code.");
        }

        log.info("User logged in: {}", user.getEmail());
        return buildAuthResponse(user);
    }

    public AuthResponse refreshToken(RefreshTokenRequest request) {
        // Same rule as every other way in: a refresh token issued before the password
        // last changed, or for an account since deleted, no longer mints sessions.
        User user = sessions.resolve(request.getRefreshToken(), SessionValidator.REFRESH)
                .orElseThrow(() -> ApiException.unauthorized("Invalid or expired refresh token"));

        return buildAuthResponse(user);
    }

    /**
     * Sends a reset code, if there is an account to send one to — and says nothing either way.
     *
     * <p>This used to throw "No account found with this email" while the endpoint above
     * it replied "If an account with this email exists…": the wording was the
     * enumeration-safe one, the behaviour was not, and anyone could test which addresses
     * were registered. Every outcome now returns normally, including the hourly limit,
     * which only ever triggers for a real account and would otherwise give it away.
     *
     * <p>Only verified accounts get a code. An unverified one has never proven the
     * address is theirs, and logging in to it already re-sends its verification code.
     */
    @Transactional
    public void requestPasswordReset(PasswordResetRequest request) {
        String email = request.getEmail().toLowerCase().trim();
        userRepository.findByEmail(email)
                .filter(User::isEmailVerified)
                .filter(u -> !u.isDeleted())
                .ifPresentOrElse(user -> {
                    try {
                        otpService.issue(user, OtpPurpose.RESET_PASSWORD);
                    } catch (ApiException e) {
                        log.warn("Password reset for {} not sent: {}", email, e.getMessage());
                    }
                }, () -> log.info("Password reset requested for an address with no usable account"));
    }

    /**
     * Sets a new password with the code from the reset e-mail, and signs the user in.
     *
     * <p>Every session the account had is ended: a reset is often what someone does
     * after their password was taken, and leaving the thief's session open would make
     * it pointless. The session returned here is issued after the revocation, so it is
     * the one that survives.
     */
    @Transactional
    public AuthResponse confirmPasswordReset(PasswordResetConfirmRequest request) {
        String email = request.getEmail().toLowerCase().trim();

        // An unknown address fails exactly like a wrong code, so this endpoint reveals
        // no more than the request one does.
        User user = userRepository.findByEmail(email)
                .filter(u -> !u.isDeleted())
                .orElseThrow(() -> ApiException.badRequest("That code is invalid or has expired."));

        otpService.verify(email, request.getCode().trim(), OtpPurpose.RESET_PASSWORD);

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.revokeSessions();
        userRepository.save(user);

        log.info("Password reset completed for {}", email);
        return buildAuthResponse(user);
    }

    /**
     * Changes the password of a signed-in user who can prove the current one.
     *
     * <p>Other devices are signed out; this one gets a fresh session back so the person
     * who just changed their password is not the one locked out by it.
     */
    @Transactional
    public AuthResponse changePassword(User user, ChangePasswordRequest request) {
        User current = userRepository.findById(user.getId())
                .orElseThrow(() -> ApiException.unauthorized("Session expired"));

        if (current.getPasswordHash() == null) {
            throw ApiException.badRequest(
                    "Ce compte a été créé avec Google et n'a pas encore de mot de passe. "
                            + "Utilisez « Mot de passe oublié » pour en définir un.");
        }
        if (!passwordEncoder.matches(request.getCurrentPassword(), current.getPasswordHash())) {
            throw ApiException.badRequest("Le mot de passe actuel est incorrect.");
        }

        current.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        current.revokeSessions();
        userRepository.save(current);

        log.info("Password changed for {}", current.getEmail());
        return buildAuthResponse(current);
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = tokenProvider.generateAccessToken(user.getId(), user.getEmail());
        String refreshToken = tokenProvider.generateRefreshToken(user.getId(), user.getEmail());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .userId(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .accountType(user.getAccountType())
                .build();
    }
}
