package com.studyplatform.auth;

import com.studyplatform.core.dto.auth.AuthResponse;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.GoogleTokenVerifier;
import com.studyplatform.core.service.GoogleAuthService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Google sign-in, minus Google.
 *
 * <p>The token verifier is substituted, because the interesting cases are all about what
 * this application does with a verified identity — link, create, or refuse — and none of
 * them can be produced by talking to the real Google. The verifier's own rules (issuer,
 * audience, signature) belong to Nimbus and to
 * {@code NimbusGoogleTokenVerifier}; what is tested here is the account handling those
 * rules protect.
 */
@Import(GoogleSignInTest.FakeVerifierConfig.class)
class GoogleSignInTest extends AbstractIntegrationTest {

    @TestConfiguration
    static class FakeVerifierConfig {
        @Bean
        @Primary
        GoogleTokenVerifier fakeVerifier() {
            return new FakeVerifier();
        }
    }

    /**
     * Hands back whatever identity the test asked for, encoded in the "token".
     * Format: {@code sub|email|verified|first|last}.
     */
    static class FakeVerifier implements GoogleTokenVerifier {
        boolean configured = true;

        @Override
        public GoogleIdentity verify(String idToken) {
            String[] parts = idToken.split("\\|", -1);
            if (parts.length < 5) {
                throw ApiException.unauthorized("That Google sign-in could not be verified.");
            }
            return new GoogleIdentity(
                    parts[0], parts[1], Boolean.parseBoolean(parts[2]), parts[3], parts[4]);
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }
    }

    @Autowired private GoogleAuthService googleAuth;
    @Autowired private UserRepository userRepository;
    @Autowired private GoogleTokenVerifier verifier;

    private String email;

    @BeforeEach
    void setUp() {
        email = "google-" + UUID.randomUUID() + "@example.com";
        ((FakeVerifier) verifier).configured = true;
    }

    private String token(String subject, String email, boolean verified) {
        return subject + "|" + email + "|" + verified + "|Ama|Mensah";
    }

    @Test
    @DisplayName("a first Google sign-in creates a verified account with no password")
    void firstSignInCreatesAnAccount() {
        AuthResponse response = googleAuth.signIn(token("sub-1", email, true), null);

        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getEmail()).isEqualTo(email);

        User created = userRepository.findByEmail(email).orElseThrow();
        assertThat(created.isEmailVerified())
                .as("Google has already proved the person controls this address; "
                        + "emailing them a code to confirm it would be ceremony")
                .isTrue();
        assertThat(created.getPasswordHash())
                .as("no password was ever set, and a sentinel would claim otherwise")
                .isNull();
        assertThat(created.getGoogleSubject()).isEqualTo("sub-1");
    }

    @Test
    @DisplayName("signing in again reuses the account rather than making a second one")
    void repeatSignInIsIdempotent() {
        googleAuth.signIn(token("sub-2", email, true), null);
        AuthResponse second = googleAuth.signIn(token("sub-2", email, true), null);

        assertThat(userRepository.findByGoogleSubject("sub-2")).isPresent();
        assertThat(second.getEmail()).isEqualTo(email);
        assertThat(userRepository.findAll().stream()
                .filter(u -> email.equals(u.getEmail()))
                .count())
                .isEqualTo(1);
    }

    @Test
    @DisplayName("a returning user is matched on Google's subject, not their email")
    void subjectSurvivesAnEmailChange() {
        googleAuth.signIn(token("sub-3", email, true), null);

        // The person changed the email on their Google account.
        String newEmail = "changed-" + UUID.randomUUID() + "@example.com";
        AuthResponse response = googleAuth.signIn(token("sub-3", newEmail, true), null);

        assertThat(userRepository.findByGoogleSubject("sub-3")).isPresent();
        assertThat(response.getUserId())
                .as("matching on email would have stranded them with a second, empty account")
                .isEqualTo(userRepository.findByGoogleSubject("sub-3").orElseThrow().getId());
    }

    @Test
    @DisplayName("Google links to an account that already had a password")
    void linksToAnExistingPasswordAccount() {
        User existing = userRepository.save(User.builder()
                .email(email)
                .passwordHash("$2a$10$abcdefghijklmnopqrstuv")
                .firstName("Kofi").lastName("Adjei")
                .accountType(AccountType.STUDENT)
                .emailVerified(true)
                .build());

        AuthResponse response = googleAuth.signIn(token("sub-4", email, true), null);

        assertThat(response.getUserId()).isEqualTo(existing.getId());
        User linked = userRepository.findById(existing.getId()).orElseThrow();
        assertThat(linked.getGoogleSubject()).isEqualTo("sub-4");
        assertThat(linked.getPasswordHash())
                .as("linking must not remove the password they already had")
                .isNotNull();
    }

    @Test
    @DisplayName("an unverified Google address cannot take over an existing account")
    void unverifiedEmailIsRefused() {
        userRepository.save(User.builder()
                .email(email)
                .passwordHash("$2a$10$abcdefghijklmnopqrstuv")
                .firstName("Kofi").lastName("Adjei")
                .accountType(AccountType.STUDENT)
                .emailVerified(true)
                .build());

        // Anyone can put any address on a Google profile without proving they own it.
        assertThatThrownBy(() -> googleAuth.signIn(token("attacker", email, false), null))
                .as("accepting this would be account takeover by typing someone's address")
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not verified");

        assertThat(userRepository.findByEmail(email).orElseThrow().getGoogleSubject())
                .as("and it must leave no trace on the account it tried to claim")
                .isNull();
    }

    @Test
    @DisplayName("linking finishes a registration that was still waiting on its code")
    void linkingVerifiesAPendingRegistration() {
        userRepository.save(User.builder()
                .email(email)
                .passwordHash("$2a$10$abcdefghijklmnopqrstuv")
                .firstName("Kofi").lastName("Adjei")
                .accountType(AccountType.STUDENT)
                .emailVerified(false)
                .build());

        googleAuth.signIn(token("sub-5", email, true), null);

        assertThat(userRepository.findByEmail(email).orElseThrow().isEmailVerified())
                .as("they have just confirmed the same address by a stronger route than "
                        + "the emailed code, so asking again would be pointless")
                .isTrue();
    }

    @Test
    @DisplayName("a server with no client id says so instead of failing obscurely")
    void unconfiguredServerRefusesClearly() {
        ((FakeVerifier) verifier).configured = false;

        assertThatThrownBy(() -> googleAuth.signIn(token("sub-6", email, true), null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("not set up");
    }
}
