package com.unmute.mail;

/** Sends one plain-text email. Swappable, so tests can collect emails instead of sending them. */
public interface Mailer {

    /**
     * Sends an email.
     *
     * @param to      the recipient's address
     * @param subject the subject line
     * @param text    the plain-text body
     */
    void send(String to, String subject, String text);
}
