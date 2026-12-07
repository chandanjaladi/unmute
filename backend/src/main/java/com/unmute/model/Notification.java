package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Something a person should see when they're back, like a talker asking for them by name. */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notifications_recipient", columnList = "recipient_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    public static final String ASKED_FOR_YOU = "asked_for_you";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Column(nullable = false, length = 30)
    private String kind;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private TalkSession session;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant readAt;
}
