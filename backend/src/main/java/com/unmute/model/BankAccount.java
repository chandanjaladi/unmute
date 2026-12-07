package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Where a companion's payouts go. Only the last four characters of the account number are kept:
 * a real payout provider would hold the full number, never this database.
 */
@Entity
@Table(name = "bank_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, unique = true)
    private User owner;

    @Column(nullable = false, length = 100)
    private String holderName;

    @Column(nullable = false, length = 100)
    private String bankName;

    @Column(nullable = false, length = 4)
    private String last4;

    @Column(nullable = false)
    private Instant updatedAt;
}
