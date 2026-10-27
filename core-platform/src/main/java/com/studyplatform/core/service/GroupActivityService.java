package com.studyplatform.core.service;

import com.studyplatform.core.spi.GroupActivitySource;
import com.studyplatform.core.spi.GroupActivitySource.GroupActivity;
import com.studyplatform.core.spi.StudyGroupLookup;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * A study group's recent activity, merged from every module that has some.
 *
 * <p>The web overview tab asked for this and the endpoint did not exist, so the feed
 * always read "Aucune activité récente dans ce groupe" — in a group where people had
 * been chatting and sharing notes all week.
 */
@Service
@Slf4j
public class GroupActivityService {

    private static final int MAX_LIMIT = 50;

    private final List<GroupActivitySource> sources;
    private final StudyGroupLookup studyGroups;

    public GroupActivityService(List<GroupActivitySource> sources, StudyGroupLookup studyGroups) {
        this.sources = sources;
        this.studyGroups = studyGroups;
    }

    /**
     * Newest first, across every source.
     *
     * <p>Membership is checked here, once, before any source is asked. A source that
     * fails is logged and skipped, as in search: one module's bad query should cost the
     * feed that module's entries, not all of them.
     */
    public List<GroupActivity> forGroup(UUID userId, UUID groupId, int limit) {
        studyGroups.requireMembership(userId, groupId);
        int capped = Math.max(1, Math.min(limit, MAX_LIMIT));

        List<GroupActivity> all = new ArrayList<>();
        for (GroupActivitySource source : sources) {
            try {
                List<GroupActivity> found = source.recentActivity(groupId, capped);
                if (found != null) {
                    all.addAll(found);
                }
            } catch (Exception e) {
                log.warn("Group activity source {} failed: {}",
                        source.getClass().getSimpleName(), e.getMessage());
            }
        }

        return all.stream()
                .filter(a -> a.at() != null)
                .sorted(Comparator.comparing(GroupActivity::at).reversed())
                .limit(capped)
                .toList();
    }
}
