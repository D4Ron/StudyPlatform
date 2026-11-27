package com.studyplatform.core.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.event.AccountDeletedEvent;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.core.repository.EmailOtpRepository;
import com.studyplatform.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Deletes an account: the person behind it becomes unidentifiable and unable to sign in.
 *
 * <p>The settings page had a "Supprimer mon compte" button that called an endpoint that
 * did not exist, behind a confirmation that promised the action was irreversible.
 *
 * <p>The row is anonymised rather than removed. Twenty-four tables reference users,
 * and some of what they hold belongs to other people as much as to this one: messages in
 * a group chat, notes and documents shared with a group. Those stay, attributed to
 * "Compte supprimé". What is erased:
 *
 * <ul>
 *   <li>here: name, e-mail, password, Google link, preferences and objectives; every
 *       one-time code; every session, which stops working at once</li>
 *   <li>groups: every membership — refused if this is the only admin of a group that
 *       other members still use, so a group is never left with nobody to run it</li>
 *   <li>study: the Google Drive connection, private notes, private documents and their
 *       files</li>
 *   <li>notifications: all of them</li>
 * </ul>
 *
 * <p>Generated guides, quizzes and scores are left with the anonymised account. They hold
 * nothing that identifies the person, and nobody else can reach them.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountDeletionService {

    private final UserRepository userRepository;
    private final EmailOtpRepository otpRepository;
    private final ApplicationEventPublisher events;

    @Transactional
    public void delete(User principal) {
        User user = userRepository.findById(principal.getId())
                .filter(u -> !u.isDeleted())
                .orElseThrow(() -> ApiException.notFound("Account not found"));

        if (DemoAuthService.DEMO_EMAIL.equals(user.getEmail())
                || DemoAuthService.DEMO_TEACHER_EMAIL.equals(user.getEmail())) {
            throw ApiException.badRequest("Le compte de démonstration ne peut pas être supprimé.");
        }

        // First, so a module that refuses does so before anything has changed.
        events.publishEvent(new AccountDeletedEvent(user.getId()));

        otpRepository.deleteByUserId(user.getId());

        user.setEmail("deleted-" + user.getId() + "@deleted.invalid");
        user.setFirstName("Compte");
        user.setLastName("supprimé");
        user.setPasswordHash(null);
        user.setGoogleSubject(null);
        user.setPreferenceDomains(null);
        user.setMonitoredFolder(null);
        user.setObjectives(null);
        user.setDeletedAt(Instant.now());
        user.revokeSessions();
        userRepository.save(user);

        log.info("Account {} deleted", user.getId());
    }
}
