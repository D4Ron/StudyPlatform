package com.studyplatform.support;

import com.studyplatform.core.notification.EmailSender;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Captures outbound email instead of sending it, so tests can assert on what a user
 * would actually receive — and read back the OTP, which is stored only as a hash and
 * is therefore unrecoverable from the database.
 *
 * <p>Registered as {@code @Primary} rather than relying on the conditions in
 * {@code MailConfig}: {@code @ConditionalOnMissingBean} is not dependable against
 * beans contributed by test configuration, whereas primary-bean selection is.
 */
@TestConfiguration
public class RecordingEmailConfiguration {

    @Bean
    @Primary
    public RecordingEmailSender recordingEmailSender() {
        return new RecordingEmailSender();
    }

    public static class RecordingEmailSender implements EmailSender {

        private static final Pattern SIX_DIGITS = Pattern.compile("\\b(\\d{6})\\b");

        public record Sent(String to, String subject, String body) {}

        private final List<Sent> sent = new CopyOnWriteArrayList<>();

        @Override
        public void send(String to, String subject, String body) {
            sent.add(new Sent(to, subject, body));
        }

        public List<Sent> all() {
            return List.copyOf(sent);
        }

        public List<Sent> to(String email) {
            return sent.stream().filter(s -> s.to().equalsIgnoreCase(email)).toList();
        }

        public int countTo(String email) {
            return to(email).size();
        }

        public void clear() {
            sent.clear();
        }

        /** The most recent code mailed to an address. */
        public String latestCodeFor(String email) {
            List<Sent> messages = to(email);
            if (messages.isEmpty()) {
                throw new AssertionError("No email was sent to " + email);
            }
            String body = messages.get(messages.size() - 1).body();
            Matcher m = SIX_DIGITS.matcher(body);
            if (!m.find()) {
                throw new AssertionError("No 6-digit code found in email body:\n" + body);
            }
            return m.group(1);
        }
    }
}
