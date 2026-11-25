package com.studyplatform.core.event;

import java.util.UUID;

/**
 * An account is being deleted. Published inside the deleting transaction.
 *
 * <p>Each module erases what it owns, so the kernel never has to know what a group or
 * a document is. A listener that must be able to refuse — the groups module, when the
 * account is the only admin of a group others still use — listens synchronously and
 * throws, which rolls the whole deletion back. Everything that cannot be rolled back,
 * like deleting stored files, waits until after commit.
 */
public record AccountDeletedEvent(UUID userId) {}
