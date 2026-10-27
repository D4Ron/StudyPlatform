package com.studyplatform.core.spi;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Something that happened in a study group, as reported by the module it happened in.
 *
 * <p>A group's activity is spread across modules: sessions and chat live in groups,
 * shared notes and documents in study. A feed that queried them directly would make
 * one feature module depend on another, which the module boundaries forbid — so, as
 * with {@link SearchProvider}, the kernel declares what an activity is and each module
 * reports its own.
 *
 * <p>Implementations do not check membership. {@code GroupActivityService} does that
 * once, before any source is asked, so a source can never be the one that forgot.
 */
public interface GroupActivitySource {

    /**
     * The most recent activity in {@code groupId}, newest first, at most {@code limit}.
     */
    List<GroupActivity> recentActivity(UUID groupId, int limit);

    /**
     * @param type     {@code SESSION}, {@code CHAT}, {@code NOTE}, {@code DOCUMENT} or
     *                 {@code MEMBER} — the clients choose an icon and label from it
     * @param title    shown as-is, so phrased in French
     * @param actorName who did it, as a display name
     */
    record GroupActivity(String type, String title, String actorName, Instant at) {}
}
