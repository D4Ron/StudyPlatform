package com.studyplatform.core.spi;

import java.util.Optional;
import java.util.UUID;

/**
 * What the rest of the platform is allowed to know about study groups.
 *
 * <p>Groups are the most widely referenced feature in the system: documents, notes,
 * competitions, and the teacher dashboard all scope themselves to one. Each was calling
 * {@code GroupService} and {@code StudyGroupRepository} directly, which made groups
 * impossible to extract without taking half the platform with it.
 *
 * <p>Almost every one of those calls was the same question — <em>is this user allowed
 * to see this group's content?</em> That check belongs to groups, not to each caller,
 * so it is the centrepiece of this port.
 */
public interface StudyGroupLookup {

    /**
     * Fails unless the user is a member of the group.
     *
     * <p>Throws rather than returning a boolean so a caller cannot forget to act on the
     * answer — an ignored {@code false} is a silent authorisation hole, whereas an
     * ignored exception is impossible.
     *
     * @throws com.studyplatform.core.exception.ApiException if the group does not exist
     *                                                       or the user is not a member
     */
    void requireMembership(UUID userId, UUID groupId);

    /** Whether the user belongs to the group. For rendering decisions, not authorisation. */
    boolean isMember(UUID userId, UUID groupId);

    /**
     * Identity and display name for a group, for callers that scope a record to one.
     *
     * @return empty if no such group exists
     */
    Optional<GroupSummary> find(UUID groupId);

    /** Groups the user belongs to. */
    java.util.List<GroupSummary> findForMember(UUID userId);

    /**
     * Ids of the group's members.
     *
     * <p>Ids rather than user records: the teacher dashboard builds its own view of each
     * student, and handing out group membership rows would let callers navigate into
     * groups' model.
     */
    java.util.List<UUID> memberIdsOf(UUID groupId);

    record GroupSummary(UUID id, String name, String description, java.time.Instant createdAt) {}
}
