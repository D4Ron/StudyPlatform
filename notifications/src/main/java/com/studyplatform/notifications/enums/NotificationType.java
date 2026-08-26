package com.studyplatform.notifications.enums;

/**
 * Kinds of in-app notification.
 *
 * <p>These values are matched by the web client's {@code NotificationType} union in
 * {@code core/models/notification.models.ts}. Adding a value here without adding it
 * there leaves the bell rendering an unlabelled entry, so keep the two in step.
 */
public enum NotificationType {

    /** A group member started a shared Pomodoro session. */
    GROUP_POMODORO_STARTED,

    /** A work session was scheduled in a group the user belongs to. */
    GROUP_SESSION_SCHEDULED,

    /** The user was mentioned in a group chat message. */
    CHAT_MENTION
}
