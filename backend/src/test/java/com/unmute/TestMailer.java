package com.unmute;

import com.unmute.mail.Mailer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** A mailer for tests: keeps every email instead of sending it. */
public class TestMailer implements Mailer {

    /**
     * One email.
     *
     * @param to      the recipient
     * @param subject the subject line
     * @param text    the body
     */
    public record Sent(String to, String subject, String text) {
    }

    /** Every email "sent", oldest first. */
    public final List<Sent> sent = new CopyOnWriteArrayList<>();

    /** Creates an empty mailer. */
    public TestMailer() {
    }

    /**
     * Keeps the email.
     *
     * @param to      the recipient
     * @param subject the subject line
     * @param text    the body
     */
    @Override
    public void send(String to, String subject, String text) {
        sent.add(new Sent(to, subject, text));
    }
}
