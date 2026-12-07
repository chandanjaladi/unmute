package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Someone reporting the other person in a session, for an admin to review. Lombok writes the getters,
 * setters, constructors and builder.
 */
@Entity
@Table(name = "reports",
        uniqueConstraints = @UniqueConstraint(name = "uk_report_once", columnNames = {"reporter_id", "session_id"}),
        indexes = @Index(name = "idx_reports_status", columnList = "status"))
@Getter
@Setter
@Builder
@AllArgsConstructor
public class Report {

    /** Why someone can be reported. */
    public enum Reason {
        /** Insults, threats or bullying. */
        HARASSMENT,
        /** Sexual or otherwise inappropriate talk. */
        INAPPROPRIATE,
        /** They seemed in danger, or put someone in danger. */
        UNSAFE,
        /** Asking for money, contact details or anything off the platform. */
        SCAM,
        /** Something else, explained in the details. */
        OTHER
    }

    /** Where a report is. */
    public enum Status {
        /** Waiting for an admin. */
        OPEN,
        /** Reviewed; no action needed. */
        DISMISSED,
        /** Reviewed; the reported account was suspended. */
        ACTIONED
    }

    /** Creates an empty report, for JPA when it loads one from the database. Code uses the builder. */
    public Report() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Who reported. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    /** Who was reported: the other person in the session. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_id", nullable = false)
    private User reported;

    /** The session it happened in. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private TalkSession session;

    /** Why. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Reason reason;

    /** What happened, in the reporter's words. */
    @Column(length = 1000)
    private String details;

    /** When it was reported. */
    @Column(nullable = false)
    private Instant createdAt;

    /** Where the report is. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Status status;

    /** The admin who reviewed it. */
    @Column(length = 30)
    private String reviewedBy;

    /** When it was reviewed. */
    private Instant reviewedAt;

    /** The admin's note. */
    @Column(length = 1000)
    private String reviewNote;
}
