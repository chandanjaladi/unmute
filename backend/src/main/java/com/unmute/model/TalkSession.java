package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Duration;
import java.time.Instant;

/**
 * One talk session: who booked it, which companion took it, how long it ran and what it cost.
 * Columns added after the first release are nullable so existing rows keep loading; the
 * getters below fill in sensible values for those older rows.
 */
@Entity
@Table(name = "talk_sessions", indexes = {
        @Index(name = "idx_talk_sessions_owner", columnList = "owner_id"),
        @Index(name = "idx_talk_sessions_status", columnList = "status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalkSession {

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

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private SessionStatus status;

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

    private Instant endedAt;

    /** "talker", "companion" or "time". */
    @Column(length = 12)
    private String endedBy;

    /** Last time the talker's screen checked in; a request nobody is watching is dropped. */
    private Instant ownerSeenAt;

    /** Minutes the talker asked to add, waiting for the companion's answer. */
    private Integer pendingExtension;

    /** The companion's latest answer to an extension request, so the talker can be told. */
    private Integer lastExtensionMinutes;
    private Boolean lastExtensionAccepted;

    /** What the session costs, in cents, including accepted extensions. */
    @Column(nullable = false)
    private int amountCents;

    /** What the companion earned, set when the session ends. */
    private Integer companionEarningsCents;

    /** True when nothing is charged: cancelled, or ended inside the free window. */
    @Column(nullable = false)
    private boolean refunded;

    public SessionStatus getStatus() {
        if (status != null) {
            return status;
        }
        return endedAt == null ? SessionStatus.ACTIVE : SessionStatus.ENDED; // rows from before matching
    }

    public int getBookedMinutes() {
        return bookedMinutes == null ? minutes : bookedMinutes;
    }

    public Instant getConnectedAt() {
        return connectedAt != null || status != null ? connectedAt : requestedAt;
    }

    public boolean isRequestDeclined() {
        return Boolean.TRUE.equals(requestDeclined);
    }

    public boolean isOpen() {
        SessionStatus s = getStatus();
        return s == SessionStatus.WAITING || s == SessionStatus.ACTIVE;
    }

    /** When the booked time runs out; null until a companion joins. */
    public Instant scheduledEnd() {
        Instant connected = getConnectedAt();
        return connected == null ? null : connected.plus(Duration.ofMinutes(minutes));
    }
}
