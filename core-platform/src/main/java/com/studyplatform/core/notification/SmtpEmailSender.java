package com.studyplatform.core.notification;

import com.studyplatform.core.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Sends through the configured SMTP server.
 *
 * <p>Registered by {@link MailConfig} only when {@code spring.mail.host} is set, so a
 * developer without SMTP credentials gets {@link LoggingEmailSender} instead of a
 * startup failure.
 */
@RequiredArgsConstructor
@Slf4j
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    @Override
    public void send(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
            log.info("Sent '{}' to {}", subject, to);
        } catch (MailException e) {
            // The failure reason is not surfaced to the caller: a delivery error should
            // not become an oracle for which addresses exist.
            log.error("Failed to send '{}' to {}: {}", subject, to, e.getMessage());
            throw ApiException.badRequest(
                    "We couldn't send the email right now. Please try again shortly.");
        }
    }
}
