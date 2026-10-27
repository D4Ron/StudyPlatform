package com.studyplatform.groups.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.spi.GroupActivitySource;
import com.studyplatform.groups.repository.ChatMessageRepository;
import com.studyplatform.groups.repository.GroupMemberRepository;
import com.studyplatform.groups.repository.WorkSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What happened in a group that the groups module itself knows about. */
@Component
@RequiredArgsConstructor
public class GroupActivityAdapter implements GroupActivitySource {

    /** Long enough to recognise the message, short enough to stay one line. */
    private static final int CHAT_PREVIEW = 80;

    private final WorkSessionRepository sessions;
    private final ChatMessageRepository chat;
    private final GroupMemberRepository members;

    @Override
    @Transactional(readOnly = true)
    public List<GroupActivity> recentActivity(UUID groupId, int limit) {
        PageRequest page = PageRequest.of(0, limit);
        List<GroupActivity> out = new ArrayList<>();

        sessions.findByGroupIdOrderByCreatedAtDesc(groupId, page).forEach(s -> out.add(
                new GroupActivity("SESSION", "Session planifiée : " + s.getTitle(),
                        name(s.getCreatedBy()), s.getCreatedAt())));

        chat.findByGroupIdOrderBySentAtDesc(groupId, page).forEach(m -> out.add(
                new GroupActivity("CHAT", "« " + preview(m.getContent()) + " »",
                        name(m.getSender()), m.getSentAt())));

        members.findByGroupIdOrderByJoinedAtDesc(groupId, page).forEach(m -> out.add(
                new GroupActivity("MEMBER", "A rejoint le groupe",
                        name(m.getUser()), m.getJoinedAt())));

        return out;
    }

    private static String preview(String content) {
        if (content == null) {
            return "";
        }
        String flat = content.replaceAll("\\s+", " ").trim();
        return flat.length() <= CHAT_PREVIEW ? flat : flat.substring(0, CHAT_PREVIEW - 1) + "…";
    }

    private static String name(User user) {
        return user == null ? "Un membre" : user.getFullName();
    }
}
