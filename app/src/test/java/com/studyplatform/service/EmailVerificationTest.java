package com.studyplatform.service;

import com.studyplatform.core.dto.auth.*;
import com.studyplatform.core.entity.EmailOtp;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.OtpPurpose;
import com.studyplatform.core.enums.EducationLevel;
import com.studyplatform.core.enums.RegistrationMode;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.EmailOtpRepository;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.groups.dto.group.CreateGroupRequest;
import com.studyplatform.groups.repository.GroupMemberRepository;
import com.studyplatform.support.AbstractIntegrationTest;
import com.studyplatform.support.RecordingEmailConfiguration.RecordingEmailSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.studyplatform.core.service.AuthService;
import com.studyplatform.groups.service.GroupService;

class EmailVerificationTest extends AbstractIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailOtpRepository otpRepository;
    @Autowired private RecordingEmailSender email;
    @Autowired private GroupService groupService;
    @Autowired private GroupMemberRepository groupMemberRepository;

    private String address;

    @BeforeEach
    void setUp() {
        email.clear();
        address = "user-" + UUID.randomUUID() + "@example.com";
    }

    private RegisterRequest registration() {
        RegisterRequest r = new RegisterRequest();
        r.setFirstName("Kofi");
        r.setLastName("Mensah");
        r.setEmail(address);
        r.setPassword("password123");
        r.setAccountType(AccountType.STUDENT);
        r.setEducationLevel(EducationLevel.UNIVERSITY);
        r.setRegistrationMode(RegistrationMode.SOLO);
        return r;
    }

    private VerifyOtpRequest verification(String code) {
        VerifyOtpRequest v = new VerifyOtpRequest();
        v.setEmail(address);
        v.setCode(code);
        return v;
    }

    private LoginRequest credentials() {
        LoginRequest l = new LoginRequest();
        l.setEmail(address);
        l.setPassword("password123");
        return l;
    }

    // ── Registration ──────────────────────────────────────────

    @Test
    void registrationCreatesUnverifiedAccountAndIssuesNoSession() {
        RegistrationResponse response = authService.register(registration());

        assertThat(response.isRequiresVerification()).isTrue();
        assertThat(response.getEmail()).isEqualTo(address);
        assertThat(userRepository.findByEmail(address).orElseThrow().isEmailVerified())
                .as("the account must not be usable until the address is confirmed")
                .isFalse();
        assertThat(email.countTo(address)).isEqualTo(1);
    }

    @Test
    void loginIsRefusedUntilVerifiedAndResendsACode() {
        authService.register(registration());
        email.clear();

        assertThatThrownBy(() -> authService.login(credentials()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("confirm your email");

        assertThat(email.countTo(address))
                .as("a blocked login should not strand the user without a code")
                .isEqualTo(1);
    }

    @Test
    void verifyingWithTheEmailedCodeLogsTheUserIn() {
        authService.register(registration());

        AuthResponse auth = authService.verifyOtp(verification(email.latestCodeFor(address)));

        assertThat(auth.getAccessToken()).isNotBlank();
        assertThat(auth.getRefreshToken()).isNotBlank();
        assertThat(auth.getEmail()).isEqualTo(address);
        assertThat(userRepository.findByEmail(address).orElseThrow().isEmailVerified()).isTrue();
    }

    @Test
    void loginSucceedsOnceVerified() {
        authService.register(registration());
        authService.verifyOtp(verification(email.latestCodeFor(address)));

        assertThat(authService.login(credentials()).getAccessToken()).isNotBlank();
    }

    // ── Code handling ─────────────────────────────────────────

    @Test
    void aWrongCodeIsRejectedAndCounted() {
        authService.register(registration());

        assertThatThrownBy(() -> authService.verifyOtp(verification("000000")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("invalid or has expired");

        assertThat(otpRepository.findActiveByEmail(address, OtpPurpose.VERIFY_EMAIL, Instant.now()).orElseThrow()
                .getAttempts()).isEqualTo(1);
    }

    @Test
    void aCodeCannotBeReplayed() {
        authService.register(registration());
        String code = email.latestCodeFor(address);

        authService.verifyOtp(verification(code));

        assertThatThrownBy(() -> authService.verifyOtp(verification(code)))
                .as("a consumed code must not work twice")
                .isInstanceOf(ApiException.class);
    }

    @Test
    void issuingANewCodeInvalidatesThePrevious() {
        authService.register(registration());
        String first = email.latestCodeFor(address);

        ResendOtpRequest resend = new ResendOtpRequest();
        resend.setEmail(address);
        authService.resendOtp(resend);

        String second = email.latestCodeFor(address);
        assertThat(second).isNotEqualTo(first);

        assertThatThrownBy(() -> authService.verifyOtp(verification(first)))
                .as("superseded codes must stop working immediately")
                .isInstanceOf(ApiException.class);

        assertThat(authService.verifyOtp(verification(second)).getAccessToken()).isNotBlank();
    }

    @Test
    void aCodeIsLockedAfterRepeatedWrongGuesses() {
        authService.register(registration());
        String realCode = email.latestCodeFor(address);

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.verifyOtp(verification("000000")))
                    .isInstanceOf(ApiException.class);
        }

        assertThatThrownBy(() -> authService.verifyOtp(verification(realCode)))
                .as("six digits is brute-forceable; the code must burn after a few tries")
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("locked");
    }

    @Test
    void anExpiredCodeIsRejected() {
        authService.register(registration());
        String code = email.latestCodeFor(address);

        EmailOtp otp = otpRepository.findActiveByEmail(address, OtpPurpose.VERIFY_EMAIL, Instant.now()).orElseThrow();
        otp.setExpiresAt(Instant.now().minusSeconds(1));
        otpRepository.save(otp);

        assertThatThrownBy(() -> authService.verifyOtp(verification(code)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void codesAreNeverStoredInPlaintext() {
        authService.register(registration());
        String code = email.latestCodeFor(address);

        EmailOtp stored = otpRepository.findActiveByEmail(address, OtpPurpose.VERIFY_EMAIL, Instant.now()).orElseThrow();

        assertThat(stored.getCodeHash())
                .as("a database leak must not hand out live verification codes")
                .isNotEqualTo(code)
                .doesNotContain(code)
                .hasSize(64); // SHA-256 hex
    }

    // ── Rate limiting and enumeration ─────────────────────────

    @Test
    void resendIsRateLimited() {
        authService.register(registration()); // first code

        ResendOtpRequest resend = new ResendOtpRequest();
        resend.setEmail(address);

        for (int i = 0; i < 4; i++) {
            authService.resendOtp(resend);
        }

        assertThatThrownBy(() -> authService.resendOtp(resend))
                .as("the endpoint must not be usable to flood an inbox")
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Too many");
    }

    @Test
    void resendForAnUnknownAddressLooksIdentical() {
        ResendOtpRequest resend = new ResendOtpRequest();
        resend.setEmail("nobody-" + UUID.randomUUID() + "@example.com");

        // Must not throw — a different response would reveal which addresses exist.
        authService.resendOtp(resend);

        assertThat(email.all()).isEmpty();
    }

    @Test
    void resendForAnAlreadyVerifiedAddressSendsNothing() {
        authService.register(registration());
        authService.verifyOtp(verification(email.latestCodeFor(address)));
        email.clear();

        ResendOtpRequest resend = new ResendOtpRequest();
        resend.setEmail(address);
        authService.resendOtp(resend);

        assertThat(email.all()).isEmpty();
    }

    @Test
    void reRegisteringAnUnverifiedAddressResumesRatherThanConflicts() {
        authService.register(registration());

        // A user who lost the email should be able to start over, not be told the
        // address is taken by an account they cannot access.
        RegistrationResponse second = authService.register(registration());

        assertThat(second.isRequiresVerification()).isTrue();
        assertThat(userRepository.findAll().stream()
                .filter(u -> u.getEmail().equals(address)).count())
                .as("resuming must not create a duplicate account")
                .isEqualTo(1);
    }

    // ── Group invite handoff ──────────────────────────────────

    @Test
    void verifyingWithAnInviteCodeJoinsTheGroup() {
        User owner = userRepository.save(User.builder()
                .email("owner-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Ama").lastName("Boateng")
                .accountType(AccountType.STUDENT).emailVerified(true).build());

        CreateGroupRequest create = new CreateGroupRequest();
        create.setName("Groupe de révision");
        var group = groupService.create(owner, create);
        String inviteCode = group.getInviteCode();

        RegisterRequest registration = registration();
        registration.setGroupInviteCode(inviteCode);
        authService.register(registration);

        VerifyOtpRequest verification = verification(email.latestCodeFor(address));
        verification.setGroupInviteCode(inviteCode);
        authService.verifyOtp(verification);

        UUID newUserId = userRepository.findByEmail(address).orElseThrow().getId();
        UUID groupId = group.getId();

        assertThat(groupMemberRepository.existsByUserIdAndGroupId(newUserId, groupId))
                .as("core-platform publishes UserEmailVerifiedEvent and the groups "
                        + "listener performs the join — this proves the handoff works")
                .isTrue();
    }

    @Test
    void membershipIsNotGrantedBeforeVerification() {
        User owner = userRepository.save(User.builder()
                .email("owner2-" + UUID.randomUUID() + "@example.com")
                .passwordHash("x").firstName("Kwame").lastName("Osei")
                .accountType(AccountType.STUDENT).emailVerified(true).build());

        CreateGroupRequest create = new CreateGroupRequest();
        create.setName("Groupe privé");
        var group = groupService.create(owner, create);
        String inviteCode = group.getInviteCode();

        RegisterRequest registration = registration();
        registration.setGroupInviteCode(inviteCode);
        authService.register(registration);

        UUID newUserId = userRepository.findByEmail(address).orElseThrow().getId();
        UUID groupId = group.getId();

        assertThat(groupMemberRepository.existsByUserIdAndGroupId(newUserId, groupId))
                .as("an unconfirmed account must never appear in someone else's group")
                .isFalse();
    }

    @Test
    void aBadInviteCodeDoesNotCostTheUserTheirSession() {
        RegisterRequest registration = registration();
        registration.setGroupInviteCode("NOPE1234");
        authService.register(registration);

        VerifyOtpRequest verification = verification(email.latestCodeFor(address));
        verification.setGroupInviteCode("NOPE1234");

        assertThat(authService.verifyOtp(verification).getAccessToken())
                .as("a stale invite code is the group's problem, not the sign-up's")
                .isNotBlank();
        assertThat(userRepository.findByEmail(address).orElseThrow().isEmailVerified()).isTrue();
    }

    @Test
    void registeringAVerifiedAddressIsAConflict() {
        authService.register(registration());
        authService.verifyOtp(verification(email.latestCodeFor(address)));

        assertThatThrownBy(() -> authService.register(registration()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already exists");
    }
}
