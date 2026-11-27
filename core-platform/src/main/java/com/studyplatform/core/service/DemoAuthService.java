package com.studyplatform.core.service;

import com.studyplatform.core.dto.auth.AuthResponse;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.AccountType;
import com.studyplatform.core.enums.EducationLevel;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import com.studyplatform.core.security.JwtTokenProvider;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Try it without signing up."
 *
 * <p>This hands out a real session to anyone who asks, so the whole design is about
 * making that impossible to switch on by accident:
 *
 * <ul>
 *   <li><b>Off unless someone says otherwise.</b> {@code DEMO_MODE} defaults to false.
 *       A deployment that never sets it never has this.</li>
 *   <li><b>Invisible when off.</b> The endpoint 404s rather than 403s, so a probe cannot
 *       tell a server with demo mode disabled from one built before the feature
 *       existed.</li>
 *   <li><b>Loud when on.</b> Startup logs a warning naming exactly what is exposed, so
 *       it cannot be left on quietly after a showcase.</li>
 *   <li><b>Server-side, not client-side.</b> The clients ask {@code /api/auth/providers}
 *       whether to draw the button. Turning it off here removes it from web and mobile
 *       at once, with no rebuild — and, more to the point, a client that draws the
 *       button anyway still gets a 404.</li>
 * </ul>
 *
 * <p>One shared account, deliberately. Minting a throwaway user per visitor would fill
 * the table with accounts nobody will ever sign into again, and a showcase wants the
 * seeded data to look the same every time it is opened. The trade is that two people
 * demoing at once share state, which is the right trade for a pitch and the wrong one
 * for a public try-it button — worth revisiting if this is ever exposed to the open
 * internet.
 *
 * <p>The account is a plain STUDENT with no password hash, so it cannot be signed into
 * through the normal login form even if someone guesses the address.
 */
@Service
@Slf4j
public class DemoAuthService {

    /** Fixed, and on a reserved TLD so it can never collide with a real address. */
    public static final String DEMO_EMAIL = "demo@edunova.invalid";

    /** The teacher side of the demo, behind the same switch as the student one. */
    public static final String DEMO_TEACHER_EMAIL = "demo-enseignant@edunova.invalid";

    private final UserRepository userRepository;
    private final JwtTokenProvider tokenProvider;
    private final boolean enabled;

    public DemoAuthService(
            UserRepository userRepository,
            JwtTokenProvider tokenProvider,
            @Value("${app.demo.enabled:false}") boolean enabled) {
        this.userRepository = userRepository;
        this.tokenProvider = tokenProvider;
        this.enabled = enabled;
    }

    @PostConstruct
    void announce() {
        if (enabled) {
            log.warn("DEMO MODE IS ON — POST /api/auth/demo will issue a session to any "
                    + "caller, with no credentials, as {}. Unset DEMO_MODE before deploying "
                    + "anywhere real.", DEMO_EMAIL);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    @Transactional
    public AuthResponse signIn() {
        return signIn(false);
    }

    /** As {@link #signIn()}, as the demo teacher when {@code teacher} is true. */
    @Transactional
    public AuthResponse signIn(boolean teacher) {
        if (!enabled) {
            // Not "forbidden": a 403 would confirm the endpoint exists and is merely
            // switched off, which is more than a stranger needs to know.
            throw ApiException.notFound("Not found");
        }

        User user = teacher
                ? userRepository.findByEmail(DEMO_TEACHER_EMAIL).orElseGet(this::createTeacher)
                : userRepository.findByEmail(DEMO_EMAIL).orElseGet(this::create);

        log.info("Demo session issued");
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

    private User create() {
        User user = userRepository.save(User.builder()
                .email(DEMO_EMAIL)
                .firstName("Visiteur")
                .lastName("Démo")
                // No hash rather than a sentinel, matching the Google path: this account
                // has no password, so the login form cannot be used to reach it.
                .passwordHash(null)
                .accountType(AccountType.STUDENT)
                .educationLevel(EducationLevel.UNIVERSITY)
                // Already verified — there is nobody to email a code to.
                .emailVerified(true)
                .build());

        log.info("Created the demo account");
        return user;
    }

    private User createTeacher() {
        User user = userRepository.save(User.builder()
                .email(DEMO_TEACHER_EMAIL)
                .firstName("Enseignant")
                .lastName("Démo")
                .passwordHash(null)
                .accountType(AccountType.TEACHER)
                .educationLevel(EducationLevel.UNIVERSITY)
                .emailVerified(true)
                .build());

        log.info("Created the demo teacher account");
        return user;
    }
}
