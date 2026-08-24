package com.studyplatform.core.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Chooses how email leaves the application.
 *
 * <p>Conditions live here rather than on the implementations because
 * {@code @ConditionalOnMissingBean} is only well-defined on {@code @Bean} methods —
 * on a scanned {@code @Component} its ordering against component scanning is not
 * guaranteed.
 */
@Configuration
@Slf4j
public class MailConfig {

    // Not @ConditionalOnProperty: application.properties resolves the host as
    // ${MAIL_HOST:}, so the property is always *present* — just empty when unset.
    // ConditionalOnProperty would match that empty value and select SMTP with no host.
    @Bean
    @ConditionalOnExpression("!'${spring.mail.host:}'.isBlank()")
    public EmailSender smtpEmailSender(
            JavaMailSender mailSender,
            @Value("${app.mail.from:no-reply@edunova.app}") String from) {
        log.info("Email delivery: SMTP (from {})", from);
        return new SmtpEmailSender(mailSender, from);
    }

    @Bean
    @ConditionalOnMissingBean(EmailSender.class)
    public EmailSender loggingEmailSender() {
        log.warn("Email delivery: LOGGING ONLY — set spring.mail.host to send real email. "
                + "Verification codes will appear in the application log.");
        return new LoggingEmailSender();
    }
}
