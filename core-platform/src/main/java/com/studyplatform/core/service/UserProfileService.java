package com.studyplatform.core.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.enums.EducationLevel;
import com.studyplatform.core.enums.RegistrationMode;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/**
 * Changes a user makes to their own profile.
 *
 * <p>Lives in a service rather than in the controller because that is where the
 * transaction boundary and the validation belong — {@code ModuleBoundaryTest} enforces
 * it, and it is right to: a controller that saves through a repository directly is one
 * refactor away from doing it without a transaction.
 */
@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserRepository userRepository;

    /**
     * Applies a partial update.
     *
     * <p>Null means "not mentioned" and is left alone, so a client that knows about only
     * some fields cannot blank the rest. An empty {@code preferenceDomains} list is not
     * null and does clear them: the person answered, and the answer was "none of these".
     */
    @Transactional
    public User update(User user, ProfileUpdate update) {
        if (update.firstName() != null && !update.firstName().isBlank()) {
            user.setFirstName(update.firstName().trim());
        }
        if (update.lastName() != null) {
            user.setLastName(update.lastName().trim());
        }
        if (update.educationLevel() != null) {
            user.setEducationLevel(
                    parse(EducationLevel.class, update.educationLevel(), "education level"));
        }
        if (update.registrationMode() != null) {
            user.setRegistrationMode(
                    parse(RegistrationMode.class, update.registrationMode(), "registration mode"));
        }
        if (update.preferenceDomains() != null) {
            user.setPreferenceDomains(String.join(",", update.preferenceDomains()));
        }
        if (update.objectives() != null) {
            user.setObjectives(update.objectives().trim());
        }
        return userRepository.save(user);
    }

    /** What the caller asked to change. Every field optional. */
    public record ProfileUpdate(
            String firstName,
            String lastName,
            String educationLevel,
            String registrationMode,
            List<String> preferenceDomains,
            String objectives) {
    }

    /**
     * Enum name to constant, as a 400 rather than a 500.
     *
     * <p>{@code valueOf} throws {@link IllegalArgumentException} on an unknown name,
     * which would reach the client as a server error for what is plainly a bad request.
     * The message lists the accepted values, because a client sending the wrong one has
     * no other way to discover the right ones.
     */
    private static <E extends Enum<E>> E parse(Class<E> type, String value, String what) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(
                    "Unknown " + what + ": " + value + ". Expected one of "
                            + Arrays.toString(type.getEnumConstants()));
        }
    }
}
