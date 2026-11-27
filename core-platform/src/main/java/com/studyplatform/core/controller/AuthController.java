package com.studyplatform.core.controller;

import com.studyplatform.core.dto.auth.*;
import com.studyplatform.core.security.GoogleTokenVerifier;
import com.studyplatform.core.service.AuthService;
import com.studyplatform.core.service.DemoAuthService;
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
    private final DemoAuthService demoAuthService;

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
     * Signs the caller in as the shared demo account, with no credentials at all.
     *
     * <p>404s unless {@code DEMO_MODE} is set on this server — see
     * {@link com.studyplatform.core.service.DemoAuthService} for why it is a 404 and not
     * a 403. The clients hide the button based on {@link #providers()}, but that is a
     * courtesy: the gate is here, not in the UI.
     */
    @PostMapping("/demo")
    public ResponseEntity<AuthResponse> demo(@RequestParam(defaultValue = "student") String role) {
        return ResponseEntity.ok(demoAuthService.signIn("teacher".equalsIgnoreCase(role)));
    }

    /**
     * What this deployment can offer at sign-in.
     *
     * <p>The clients ask before drawing each button. Showing one that cannot work — a
     * Google button on a server with no client id, a demo button on a server with demo
     * mode off — is worse than not showing it, because the failure only appears after
     * the person has already committed to the action.
     */
    @GetMapping("/providers")
    public ResponseEntity<Map<String, Boolean>> providers() {
        return ResponseEntity.ok(Map.of(
                "google", googleTokenVerifier.isConfigured(),
                "demo", demoAuthService.isEnabled()));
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
                "message", "Si un compte vérifié utilise cette adresse, un code de "
                        + "réinitialisation vient de lui être envoyé."));
    }

    /** The code from the reset e-mail and a new password; answers with a fresh session. */
    @PostMapping("/reset-password/confirm")
    public ResponseEntity<AuthResponse> confirmPasswordReset(
            @Valid @RequestBody PasswordResetConfirmRequest request) {
        return ResponseEntity.ok(authService.confirmPasswordReset(request));
    }
}
