package com.studyplatform.groups.dto.group;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * What a student sees of a group before deciding to join it.
 *
 * <p>Name, description and size — enough to recognise the group the code belongs to,
 * and nothing a member list would reveal. No invite code either: the caller already
 * has it, and echoing it back adds nothing.
 */
@Data
@Builder
public class GroupPreviewResponse {
    private UUID id;
    private String name;
    private String description;
    private long memberCount;
    private boolean alreadyMember;
}
