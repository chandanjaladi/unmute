package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Money moved from a companion's balance to their bank account. Lombok writes the getters,
 * setters, constructors and builder.
 */
@Entity
@Table(name = "payouts", indexes = @Index(name = "idx_payouts_listener", columnList = "listener_id"))
@Getter
@Setter
@Builder
@AllArgsConstructor
public class Payout {

    /** Creates an empty Payout, for JPA when it loads one from the database. Code uses the builder. */
    public Payout() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The companion who was paid. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listener_id", nullable = false)
    private User listener;

    /** How much was transferred, in cents. */
    @Column(nullable = false)
    private int amountCents;

    /** The account it went to, as shown at the time. */
    @Column(nullable = false, length = 100)
    private String bankName;

    /** The last four characters of that account's number. */
    @Column(nullable = false, length = 4)
    private String last4;

    /** When the transfer was made. */
    @Column(nullable = false)
    private Instant createdAt;
}
