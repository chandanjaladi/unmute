package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Money moved from a companion's balance to their bank account. */
@Entity
@Table(name = "payouts", indexes = @Index(name = "idx_payouts_listener", columnList = "listener_id"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listener_id", nullable = false)
    private User listener;

    @Column(nullable = false)
    private int amountCents;

    /** The account it went to, as shown at the time. */
    @Column(nullable = false, length = 100)
    private String bankName;

    @Column(nullable = false, length = 4)
    private String last4;

    @Column(nullable = false)
    private Instant createdAt;
}
