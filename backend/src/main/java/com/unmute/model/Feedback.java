package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * How a session felt to one of its two people: a 1 to 5 rating and an optional comment. A talker's
 * rating counts towards their companion's average. Lombok writes the getters, setters, constructors and builder.
 */
@Entity
@Table(name = "feedback",
        uniqueConstraints = @UniqueConstraint(name = "uk_feedback_once", columnNames = {"session_id", "author_id"}))
@Getter
@Setter
@Builder
@AllArgsConstructor
public class Feedback {

    /** Creates an empty feedback, for JPA when it loads one from the database. Code uses the builder. */
    public Feedback() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The session it's about. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private TalkSession session;

    /** Who gave it. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    /** True when the author was the talker; false for the companion. */
    @Column(nullable = false)
    private boolean fromTalker;

    /** 1 (not good) to 5 (really helped). */
    @Column(nullable = false)
    private int rating;

    /** Anything else they wanted to say. */
    @Column(length = 500)
    private String comment;

    /** When it was given or last changed. */
    @Column(nullable = false)
    private Instant createdAt;
}
