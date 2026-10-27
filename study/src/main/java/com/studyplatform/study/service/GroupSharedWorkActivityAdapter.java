package com.studyplatform.study.service;

import com.studyplatform.core.entity.User;
import com.studyplatform.core.spi.GroupActivitySource;
import com.studyplatform.study.repository.DocumentRepository;
import com.studyplatform.study.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Work shared into a group: notes marked for the group, and documents uploaded to it.
 *
 * <p>Only what is already visible to every member. A personal note that happens to
 * carry a group id but is not shared stays out, because the feed is read by people
 * who could not open it.
 */
@Component
@RequiredArgsConstructor
public class GroupSharedWorkActivityAdapter implements GroupActivitySource {

    private final NoteRepository notes;
    private final DocumentRepository documents;

    @Override
    @Transactional(readOnly = true)
    public List<GroupActivity> recentActivity(UUID groupId, int limit) {
        PageRequest page = PageRequest.of(0, limit);
        List<GroupActivity> out = new ArrayList<>();

        notes.findByGroupIdAndSharedWithGroupTrueAndDeletedFalseOrderByUpdatedAtDesc(groupId, page)
                .forEach(n -> out.add(new GroupActivity("NOTE",
                        "Note partagée : " + n.getTitle(), name(n.getAuthor()), n.getUpdatedAt())));

        documents.findByGroupIdOrderByUploadedAtDesc(groupId, page)
                .forEach(d -> out.add(new GroupActivity("DOCUMENT",
                        "Document partagé : " + d.getFilename(), name(d.getUploadedBy()),
                        d.getUploadedAt())));

        return out;
    }

    private static String name(User user) {
        return user == null ? "Un membre" : user.getFullName();
    }
}
