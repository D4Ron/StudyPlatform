package com.studyplatform.groups.service;

import com.studyplatform.groups.dto.group.JoinGroupRequest;
import com.studyplatform.core.event.UserEmailVerifiedEvent;
import com.studyplatform.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import com.studyplatform.core.entity.User;

/**
 * Joins a user to a study group when they verify an email address that was registered
 * with an invite code.
 *
 * <p>The groups feature reaches for this, rather than authentication pushing it: the
 * shared kernel publishes {@link UserEmailVerifiedEvent} and knows nothing about
 * groups, which is what allows this code to be lifted into its own module later
 * without touching the authentication flow.
 *
 * <p>The join deliberately happens at verification rather than registration, so an
 * unconfirmed account never appears in somebody else's group.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GroupInviteOnVerificationListener {

    private final GroupService groupService;
    private final UserRepository userRepository;

    /**
     * Runs after verification has committed, in a transaction of its own.
     *
     * <p>Both parts matter. {@code GroupService.join} is itself transactional, so a bad
     * invite code marks the surrounding transaction rollback-only — and catching the
     * exception does not clear that flag. Sharing the caller's transaction therefore
     * meant a stale invite code silently rolled back the email verification itself,
     * costing the user the session they had just earned. {@code REQUIRES_NEW} confines
     * the damage, and {@code AFTER_COMMIT} guarantees the account is already verified
     * before the join is even attempted.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onUserEmailVerified(UserEmailVerifiedEvent event) {
        if (!event.hasGroupInvite()) {
            return;
        }

        userRepository.findById(event.userId()).ifPresent(user -> {
            try {
                JoinGroupRequest request = new JoinGroupRequest();
                request.setInviteCode(event.groupInviteCode());
                groupService.join(user, request);
                log.info("User {} joined group via invite code", user.getEmail());
            } catch (Exception e) {
                // A stale or mistyped invite code must not cost the user the verified
                // session they just earned — they can join manually afterwards.
                log.warn("Group join failed for {}: {}", user.getEmail(), e.getMessage());
            }
        });
    }
}
