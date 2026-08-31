package com.studyplatform.groups.service;

import com.studyplatform.core.spi.StudyGroupLookup;
import com.studyplatform.groups.entity.StudyGroup;
import com.studyplatform.groups.repository.GroupMemberRepository;
import com.studyplatform.groups.repository.StudyGroupRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Groups' implementation of its own published surface. */
@Service
@RequiredArgsConstructor
public class StudyGroupLookupAdapter implements StudyGroupLookup {

    private final StudyGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupService groupService;

    /** Delegates so there is one definition of membership, not two that can drift. */
    @Override
    public void requireMembership(UUID userId, UUID groupId) {
        groupService.requireMembership(userId, groupId);
    }

    @Override
    public boolean isMember(UUID userId, UUID groupId) {
        return memberRepository.existsByUserIdAndGroupId(userId, groupId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GroupSummary> find(UUID groupId) {
        return groupRepository.findById(groupId).map(this::toSummary);
    }

    /**
     * Transactional because membership rows reach their group lazily, and the caller
     * has no session to fault it in with.
     */
    @Override
    @Transactional(readOnly = true)
    public List<GroupSummary> findForMember(UUID userId) {
        return memberRepository.findByUserId(userId).stream()
                .map(member -> toSummary(member.getGroup()))
                .toList();
    }

    @Override
    public List<UUID> memberIdsOf(UUID groupId) {
        return memberRepository.findByGroupId(groupId).stream()
                .map(member -> member.getUser().getId())
                .toList();
    }

    private GroupSummary toSummary(StudyGroup group) {
        return new GroupSummary(group.getId(), group.getName(),
                group.getDescription(), group.getCreatedAt());
    }
}
