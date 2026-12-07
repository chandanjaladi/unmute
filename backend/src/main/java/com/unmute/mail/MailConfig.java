package com.unmute.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Chooses how email goes out: through SMTP when {@code spring.mail.host} is set (Spring Boot then
 * provides a {@link JavaMailSender}), otherwise written to the log so local testing still works.
 */
@Configuration
public class MailConfig {

    /** Where problems are reported. */
    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    /** Creates the configuration; Spring finds it through {@code @Configuration}. */
    public MailConfig() {
    }

    /**
     * The app's mailer.
     *
     * @param smtp the SMTP sender, present only when {@code spring.mail.host} is set
     * @param from the From address, from {@code unmute.mail.from}
     * @return a mailer that sends through SMTP, or one that logs each email
     */
    @Bean
    Mailer mailer(ObjectProvider<JavaMailSender> smtp, @Value("${unmute.mail.from:Unmute <no-reply@unmute.local>}") String from) {
        JavaMailSender sender = smtp.getIfAvailable();
        if (sender == null) {
            log.info("No spring.mail.host set: emails will be written to the log instead of sent.");
            return (to, subject, text) -> log.info("Email to {} | {}\n{}", to, subject, text);
        }
        return (to, subject, text) -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            try {
                sender.send(message);
            } catch (MailException e) {
                // A mail outage mustn't break the request that triggered the email.
                log.warn("Could not send email to {}: {}", to, e.getMessage());
            }
        };
    }
}
