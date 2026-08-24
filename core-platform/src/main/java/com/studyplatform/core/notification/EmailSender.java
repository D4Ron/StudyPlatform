package com.studyplatform.core.notification;

/**
 * Outbound email, behind an interface so features never touch a mail API directly.
 *
 * <p>When the {@code notifications} module is extracted this becomes its public API,
 * and the SMTP implementation becomes an internal detail — the same seam that would
 * let delivery move to Gmail's API or a transactional provider later.
 */
public interface EmailSender {

    /**
     * @param to      recipient address
     * @param subject subject line
     * @param body    plain-text body
     */
    void send(String to, String subject, String body);
}
