package com.studyplatform.core.controller;

import com.studyplatform.core.dto.auth.*;
import com.studyplatform.core.security.GoogleTokenVerifier;
import com.studyplatform.core.service.AuthService;
import com.studyplatform.core.service.GoogleAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final GoogleAuthService googleAuthService;
    private final GoogleTokenVerifier googleTokenVerifier;

    /**
     * Creates an unverified account and emails a code. Returns no tokens — the session
     * is established by {@link #verifyOtp}.
     */
    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    /** Confirms the emailed code. This is what actually logs a new user in. */
    @PostMapping("/verify-otp")
    public ResponseEntity<AuthResponse> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ResponseEntity.ok(authService.verifyOtp(request));
    }

    /**
     * Sends a fresh code. Always reports success so the endpoint cannot be used to
     * discover which addresses are registered.
     */
    @PostMapping("/resend-otp")
    public ResponseEntity<Map<String, String>> resendOtp(
            @Valid @RequestBody ResendOtpRequest request) {
        authService.resendOtp(request);
        return ResponseEntity.ok(Map.of(
                "message", "If that address has a pending registration, a new code is on its way."));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /**
     * Exchanges a Google ID token for a session on this platform.
     *
     * <p>Skips the OTP step, and should: the code exists to prove the person controls
     * the address, and Google has already proved it. The Google token is verified once
     * and discarded — every request after this one runs on our own tokens.
     */
    @PostMapping("/google")
    public ResponseEntity<AuthResponse> google(@Valid @RequestBody GoogleSignInRequest request) {
        return ResponseEntity.ok(
                googleAuthService.signIn(request.getIdToken(), request.getGroupInviteCode()));
    }

    /**
     * Whether this deployment can offer Google sign-in.
     *
     * <p>The clients ask before drawing the button. Showing one that cannot work — on a
     * server with no client id configured — is worse than not showing it, because the
     * failure only appears after the person has already picked a Google account.
     */
    @GetMapping("/providers")
    public ResponseEntity<Map<String, Boolean>> providers() {
        return ResponseEntity.ok(Map.of("google", googleTokenVerifier.isConfigured()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refreshToken(request));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody PasswordResetRequest request) {
        authService.requestPasswordReset(request);
        return ResponseEntity.ok(Map.of(
                "message", "If an account with this email exists, a reset link has been sent"));
    }
}
