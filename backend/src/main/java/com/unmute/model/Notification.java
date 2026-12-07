package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Something a person should see when they're back, like a talker asking for them by name.
 * Lombok writes the getters, setters, constructors and builder.
 */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_recipient", columnList = "recipient_id"))
@Getter
@Setter
@Builder
@AllArgsConstructor
public class Notification {

    /** Creates an empty Notification, for JPA when it loads one from the database. Code uses the builder. */
    public Notification() {
    }

    /** A talker asked for this companion by name while they were away. */
    public static final String ASKED_FOR_YOU = "asked_for_you";

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Who the notification is for. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    /** What happened, such as {@link #ASKED_FOR_YOU}. */
    @Column(nullable = false, length = 30)
    private String kind;

    /** The session it is about, if any. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private TalkSession session;

    /** When it was created. */
    @Column(nullable = false)
    private Instant createdAt;

    /** When the recipient opened their notifications; null while unread. */
    private Instant readAt;
}
