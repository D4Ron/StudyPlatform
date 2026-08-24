package com.studyplatform.core.event;

import java.util.UUID;

/**
 * Published when a user confirms their email address and their account becomes real.
 *
 * <p>This exists to keep the dependency arrow pointing one way. Registration can carry
 * a group invite code, and acting on it means joining a study group — but
 * {@code core-platform} must not call into the groups feature, or the shared kernel
 * would depend on a feature module and nothing could be extracted.
 *
 * <p>So the kernel states what happened and stays ignorant of who cares. The groups
 * code listens and performs the join. Adding another reaction later — a welcome
 * notification, a starter badge — means adding a listener, not editing this class or
 * the authentication flow.
 *
 * @param userId          the user who just verified
 * @param groupInviteCode invite code supplied during registration, may be null
 */
public record UserEmailVerifiedEvent(UUID userId, String groupInviteCode) {

    public boolean hasGroupInvite() {
        return groupInviteCode != null && !groupInviteCode.isBlank();
    }
}
