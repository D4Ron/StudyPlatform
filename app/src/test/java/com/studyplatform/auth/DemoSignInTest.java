package com.studyplatform.auth;

import com.studyplatform.core.dto.auth.AuthResponse;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import com.studyplatform.core.service.DemoAuthService;
import com.studyplatform.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Demo sign-in, which hands out a session with no credentials.
 *
 * <p>The case that matters most is the one where the feature is switched off, because
 * that is the state every real deployment runs in. A regression there would not break a
 * demo — it would silently open an unauthenticated door on production, which is exactly
 * the kind of failure nobody notices until it is found by someone else.
 */
class DemoSignInTest extends AbstractIntegrationTest {

    @Autowired
    UserRepository userRepository;

    @Autowired
    JwtTokenProvider tokenProvider;

    private DemoAuthService service(boolean enabled) {
        return new DemoAuthService(userRepository, tokenProvider, enabled);
    }

    @Test
    @DisplayName("disabled: refuses, and says nothing about the endpoint existing")
    void disabledRefuses() {
        assertThatThrownBy(() -> service(false).signIn())
                .isInstanceOf(ApiException.class)
                // 404 rather than 403 on purpose: a 403 would confirm to a stranger that
                // the endpoint is real and merely switched off.
                .hasMessageContaining("Not found");

        assertThat(service(false).isEnabled()).isFalse();
    }

    @Test
    @DisplayName("disabled: creates no account as a side effect")
    void disabledCreatesNothing() {
        long before = userRepository.count();
        assertThatThrownBy(() -> service(false).signIn()).isInstanceOf(ApiException.class);
        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("enabled: issues a usable session for a plain student account")
    void enabledIssuesSession() {
        AuthResponse response = service(true).signIn();

        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getRefreshToken()).isNotBlank();
        assertThat(response.getAccountType()).isEqualTo(AccountType.STUDENT);
        assertThat(tokenProvider.validateToken(response.getAccessToken())).isTrue();
    }

    @Test
    @DisplayName("enabled twice: reuses the one account rather than piling up users")
    void enabledReusesAccount() {
        AuthResponse first = service(true).signIn();
        long afterFirst = userRepository.count();

        AuthResponse second = service(true).signIn();

        assertThat(second.getUserId()).isEqualTo(first.getUserId());
        assertThat(userRepository.count()).isEqualTo(afterFirst);
    }

    @Test
    @DisplayName("teacher side: a separate teacher account, with no password, behind the same switch")
    void teacherSide() {
        assertThatThrownBy(() -> service(false).signIn(true)).isInstanceOf(ApiException.class);

        AuthResponse teacher = service(true).signIn(true);
        AuthResponse student = service(true).signIn(false);

        assertThat(teacher.getAccountType()).isEqualTo(AccountType.TEACHER);
        assertThat(teacher.getUserId()).isNotEqualTo(student.getUserId());
        assertThat(userRepository.findById(teacher.getUserId()))
                .get()
                .satisfies(user -> assertThat(user.getPasswordHash()).isNull());
    }

    @Test
    @DisplayName("the demo account has no password, so the login form cannot reach it")
    void demoAccountHasNoPassword() {
        AuthResponse response = service(true).signIn();

        assertThat(userRepository.findById(response.getUserId()))
                .get()
                .satisfies(user -> assertThat(user.getPasswordHash()).isNull());
    }
}
