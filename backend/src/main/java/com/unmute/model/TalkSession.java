package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Duration;
import java.time.Instant;

/**
 * One talk session: who booked it, which companion took it, how long it ran and what it cost.
 * Columns added after the first release are nullable so existing rows keep loading; the
 * getters below fill in sensible values for those older rows. Lombok writes the other getters,
 * setters, constructors and builder.
 */
@Entity
@Table(name = "talk_sessions", indexes = {
        @Index(name = "idx_talk_sessions_owner", columnList = "owner_id"),
        @Index(name = "idx_talk_sessions_status", columnList = "status")
})
@Getter
@Setter
@Builder
@AllArgsConstructor
public class TalkSession {

    /** Creates an empty TalkSession, for JPA when it loads one from the database. Code uses the builder. */
    public TalkSession() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The person who booked the session and is talking. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    /** The companion who accepted it; null while waiting. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listener_id")
    private User listener;

    /** "Talk to them again": only this companion is offered the request. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_listener_id")
    private User requestedListener;

    /** The requested companion said no; the talker decides what happens next. */
    private Boolean requestDeclined;

    /** Where the session is: waiting, active, ended or cancelled. Null on rows from before matching. */
    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private SessionStatus status;

    /** The language chosen for the session, such as "Telugu". */
    @Column(nullable = false, length = 40)
    private String language;

    /** Minutes booked, including accepted extensions. */
    @Column(nullable = false)
    private int minutes;

    /** Minutes booked at checkout. The free-cancel rule is measured against this. */
    private Integer bookedMinutes;

    /** The name shared with the companion; blank means anonymous. */
    @Column(length = 40)
    private String displayName;

    /** When the session was booked. (Column kept from the first release.) */
    @Column(name = "started_at", nullable = false)
    private Instant requestedAt;

    /** When a companion joined and the clock started. */
    private Instant connectedAt;

    /** When the session ended or was cancelled. */
    private Instant endedAt;

    /** "talker", "companion" or "time". */
    @Column(length = 12)
    private String endedBy;

    /** Last time the talker's screen checked in; a request nobody is watching is dropped. */
    private Instant ownerSeenAt;

    /** Minutes the talker asked to add, waiting for the companion's answer. */
    private Integer pendingExtension;

    /** How many minutes the latest answered request for more time asked for, so the talker can be told. */
    private Integer lastExtensionMinutes;

    /** Whether the companion said yes to that latest request for more time. */
    private Boolean lastExtensionAccepted;

    /** What the session costs, in cents, including accepted extensions. */
    @Column(nullable = false)
    private int amountCents;

    /** What the companion earned, set when the session ends. */
    private Integer companionEarningsCents;

    /** True when nothing is charged: cancelled, or ended inside the free window. */
    @Column(nullable = false)
    private boolean refunded;

    /**
     * Where the session is. Rows from before matching have no status; they count as ended once
     * they have an end time, otherwise as active.
     *
     * @return the status
     */
    public SessionStatus getStatus() {
        if (status != null) {
            return status;
        }
        return endedAt == null ? SessionStatus.ACTIVE : SessionStatus.ENDED; // rows from before matching
    }

    /**
     * Minutes booked at checkout, before any added time.
     *
     * @return the booked minutes; for older rows, the total minutes
     */
    public int getBookedMinutes() {
        return bookedMinutes == null ? minutes : bookedMinutes;
    }

    /**
     * When the companion joined and the clock started. Rows from before matching started their clock
     * when booked, so for those this is the booking time.
     *
     * @return when the clock started, or null while still waiting
     */
    public Instant getConnectedAt() {
        return connectedAt != null || status != null ? connectedAt : requestedAt;
    }

    /**
     * Whether the companion asked for by name said no.
     *
     * @return true if they declined
     */
    public boolean isRequestDeclined() {
        return Boolean.TRUE.equals(requestDeclined);
    }

    /**
     * Whether the session is still going: waiting for a companion or running.
     *
     * @return true if waiting or active
     */
    public boolean isOpen() {
        SessionStatus s = getStatus();
        return s == SessionStatus.WAITING || s == SessionStatus.ACTIVE;
    }

    /**
     * When the booked time runs out, including accepted extra time.
     *
     * @return the end time, or null until a companion joins
     */
    public Instant scheduledEnd() {
        Instant connected = getConnectedAt();
        return connected == null ? null : connected.plus(Duration.ofMinutes(minutes));
    }
}
