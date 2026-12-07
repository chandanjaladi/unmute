package com.unmute.service;

import com.unmute.mail.Mailer;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.push.PushService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Reaches a companion who isn't in the app when a talker asks for them by name: a push alert to every
 * browser they turned alerts on in, and an email if they asked for those.
 */
@Service
public class AwayAlerts {

    /** Sends push alerts. */
    private final PushService push;
    /** Sends emails. */
    private final Mailer mailer;
    /** Where people open the app, for the link in the email. */
    private final String publicUrl;

    /**
     * Creates the service.
     *
     * @param push      sends push alerts
     * @param mailer    sends emails
     * @param publicUrl where people open the app, from {@code unmute.public-url}
     */
    public AwayAlerts(PushService push, Mailer mailer, @Value("${unmute.public-url:http://localhost:3000}") String publicUrl) {
        this.push = push;
        this.mailer = mailer;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    /**
     * Tells a companion that a talker asked for them by name and is waiting.
     *
     * @param companion the companion
     * @param session   the waiting session
     */
    public void askedForYou(User companion, TalkSession session) {
        String who = session.getDisplayName() == null ? "Someone you talked with" : session.getDisplayName();
        String title = who + " asked for you";
        String detail = session.getLanguage() + " · " + session.getMinutes() + " min · you'd earn "
                + money(Pricing.companionCents(session.getMinutes()));
        push.sendTo(companion, title, detail + ". They're waiting.", "/listen");
        if (Boolean.TRUE.equals(companion.getEmailAlerts()) && companion.getEmail() != null) {
            mailer.send(companion.getEmail(), title + " on Unmute", """
                    Hi %s,

                    %s asked for you by name and is waiting to talk.
                    %s

                    Open the Listen page to accept: %s/listen

                    You get these emails because you turned on email alerts. You can turn them off on the Listen page.

                    Unmute
                    """.formatted(companion.firstName(), who, detail, publicUrl));
        }
    }

    /**
     * An amount of cents as dollars.
     *
     * @param cents the amount
     * @return such as "$4.75"
     */
    private static String money(int cents) {
        return String.format("$%d.%02d", cents / 100, cents % 100);
    }
}
