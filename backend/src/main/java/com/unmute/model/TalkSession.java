package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** One talk session someone booked: what they chose, when it ran and what it cost. */
@Entity
@Table(name = "talk_sessions", indexes = @Index(name = "idx_talk_sessions_owner", columnList = "owner_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalkSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 40)
    private String language;

    /** Minutes booked, including any extensions. */
    @Column(nullable = false)
    private int minutes;

    /** The name shared with the companion; blank means anonymous. */
    @Column(length = 40)
    private String displayName;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant endedAt;

    /** What the session costs, in cents. */
    @Column(nullable = false)
    private int amountCents;

    /** True when the session ended inside the free change-of-heart window, so nothing is charged. */
    @Column(nullable = false)
    private boolean refunded;

    public boolean isActive() {
        return endedAt == null;
    }
}
