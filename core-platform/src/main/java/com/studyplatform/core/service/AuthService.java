package com.studyplatform.core.service;

import com.studyplatform.core.dto.auth.*;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.event.UserEmailVerifiedEvent;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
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
        String refreshToken = request.getRefreshToken();

        if (!tokenProvider.validateToken(refreshToken)) {
            throw ApiException.unauthorized("Invalid or expired refresh token");
        }

        if (!"refresh".equals(tokenProvider.getTokenType(refreshToken))) {
            throw ApiException.unauthorized("Token is not a refresh token");
        }

        String email = tokenProvider.getEmailFromToken(refreshToken);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.unauthorized("User not found"));

        return buildAuthResponse(user);
    }

    public void requestPasswordReset(PasswordResetRequest request) {
        // For now, just verify the email exists.
        // In production: generate a reset token, store it with expiry,
        // and send an email with a reset link.
        userRepository.findByEmail(request.getEmail().toLowerCase().trim())
                .orElseThrow(() -> ApiException.notFound("No account found with this email"));

        log.info("Password reset requested for: {}", request.getEmail());
        // TODO: Implement email sending with reset token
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
