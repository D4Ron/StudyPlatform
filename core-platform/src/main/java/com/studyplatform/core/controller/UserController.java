package com.studyplatform.core.controller;

import com.studyplatform.core.entity.User;
import java.util.Arrays;
import com.studyplatform.core.security.CurrentUser;
import com.studyplatform.core.security.UserPrincipal;
import com.studyplatform.core.service.UserProfileService;
import com.studyplatform.core.service.AuthService;
import com.studyplatform.core.service.AccountDeletionService;
import com.studyplatform.core.dto.auth.AuthResponse;
import com.studyplatform.core.dto.auth.ChangePasswordRequest;
import jakarta.validation.Valid;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserProfileService userProfileService;
    private final AuthService authService;
    private final AccountDeletionService accountDeletionService;

    @GetMapping("/me")
    public ResponseEntity<UserProfile> getCurrentUser(@CurrentUser UserPrincipal principal) {
        return ResponseEntity.ok(profileOf(principal.getUser()));
    }

    private static UserProfile profileOf(User user) {
        return UserProfile.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .accountType(user.getAccountType().name())
                .educationLevel(user.getEducationLevel() != null
                        ? user.getEducationLevel().name() : null)
                .registrationMode(user.getRegistrationMode() != null
                        ? user.getRegistrationMode().name() : null)
                .preferenceDomains(user.getPreferenceDomains() != null
                        ? Arrays.asList(user.getPreferenceDomains().split(","))
                        : List.of())
                .objectives(user.getObjectives())
                .createdAt(user.getCreatedAt())
                .build();
    }

    /**
     * Fills in what registration did not ask for.
     *
     * <p>Needed because three of the four ways into this platform skip the long form
     * entirely — Google sign-in, demo mode, and a mobile registration that only collects
     * a name and password. Without this, those accounts would carry defaults forever and
     * recommendations would have nothing to work from.
     *
     * <p>A patch, not a put: every field is optional and a null one is left alone, so a
     * client that only knows about some of them cannot blank the rest.
     */
    /**
     * Changes the password. Other devices are signed out; this one receives a fresh
     * session in the response, so the client must store it in place of the old one.
     */
    @PostMapping("/me/password")
    public ResponseEntity<AuthResponse> changePassword(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        return ResponseEntity.ok(authService.changePassword(principal.getUser(), request));
    }

    /** Deletes the account. See {@link AccountDeletionService} for what goes and what stays. */
    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteAccount(@CurrentUser UserPrincipal principal) {
        accountDeletionService.delete(principal.getUser());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me")
    public ResponseEntity<UserProfile> updateCurrentUser(
            @CurrentUser UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        User updated = userProfileService.update(
                principal.getUser(),
                new UserProfileService.ProfileUpdate(
                        request.getFirstName(),
                        request.getLastName(),
                        request.getEducationLevel(),
                        request.getRegistrationMode(),
                        request.getPreferenceDomains(),
                        request.getObjectives()));

        return ResponseEntity.ok(profileOf(updated));
    }

    @Data
    public static class UpdateProfileRequest {
        private String firstName;
        private String lastName;
        /** Must name an {@code EducationLevel}. */
        private String educationLevel;
        /** Must name a {@code RegistrationMode}. */
        private String registrationMode;
        private List<String> preferenceDomains;
        private String objectives;
    }

    @Data
    @Builder
    public static class UserProfile {
        private UUID id;
        private String firstName;
        private String lastName;
        private String email;
        private String accountType;
        private String educationLevel;
        private String registrationMode;
        private List<String> preferenceDomains;
        private String objectives;
        private Instant createdAt;
    }
}
