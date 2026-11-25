package com.studyplatform.groups.service;

import com.studyplatform.core.event.AccountDeletedEvent;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.groups.entity.GroupMember;
import com.studyplatform.groups.enums.GroupRole;
import com.studyplatform.groups.repository.GroupMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Takes a deleted account out of every group — or refuses the deletion.
 *
 * <p>Synchronous on purpose: it runs inside the deleting transaction, so throwing here
 * rolls the whole deletion back before anything has changed. It refuses for the one
 * case leaving would do harm: the only admin of a group other people still use. Same
 * rule as leaving a group by hand, said in terms of what to do about it.
 */
@Component
@RequiredArgsConstructor
public class AccountDeletionGroupListener {

    private final GroupMemberRepository members;
    private final GroupService groupService;

    @EventListener
    public void onAccountDeleted(AccountDeletedEvent event) {
        List<GroupMember> memberships = members.findByUserId(event.userId());

        // Check every group before leaving any, so a refusal names the group and the
        // student is not half removed from the others.
        for (GroupMember m : memberships) {
            if (m.getRole() != GroupRole.ADMIN) {
                continue;
            }
            var groupId = m.getGroup().getId();
            boolean soleAdmin = members.findByGroupIdAndRole(groupId, GroupRole.ADMIN).size() <= 1;
            boolean othersRemain = members.countByGroupId(groupId) > 1;
            if (soleAdmin && othersRemain) {
                throw ApiException.conflict(
                        "Vous êtes le seul administrateur du groupe « " + m.getGroup().getName()
                                + " ». Nommez un autre administrateur avant de supprimer votre compte.");
            }
        }

        for (GroupMember m : memberships) {
            groupService.leave(event.userId(), m.getGroup().getId());
        }
    }
}
