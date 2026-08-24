package com.studyplatform.core.notification;

import lombok.extern.slf4j.Slf4j;

/**
 * Fallback used when no SMTP server is configured — writes the message to the log
 * instead of sending it, so local development and tests can complete an OTP flow
 * without mail credentials.
 *
 * <p>It logs a warning on every send. If this is ever active in a deployed
 * environment, verification codes are going to the application log rather than to
 * users, and that needs to be impossible to miss.
 */
@Slf4j
public class LoggingEmailSender implements EmailSender {

    @Override
    public void send(String to, String subject, String body) {
        log.warn("""

                        ┌─ EMAIL NOT SENT — no SMTP configured (spring.mail.host is unset) ─
                        │ To:      {}
                        │ Subject: {}
                        │ {}
                        └──────────────────────────────────────────────────────────────────""",
                to, subject, body.replace("\n", "\n│ "));
    }
}
