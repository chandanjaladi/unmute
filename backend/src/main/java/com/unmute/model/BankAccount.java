package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Where a companion's payouts go. Only the last four characters of the account number are kept:
 * a real payout provider would hold the full number, never this database. Lombok writes the
 * getters, setters, constructors and builder.
 */
@Entity
@Table(name = "bank_accounts")
@Getter
@Setter
@Builder
@AllArgsConstructor
public class BankAccount {

    /** Creates an empty BankAccount, for JPA when it loads one from the database. Code uses the builder. */
    public BankAccount() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The companion the account belongs to; each companion has at most one. */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, unique = true)
    private User owner;

    /** Name on the account. */
    @Column(nullable = false, length = 100)
    private String holderName;

    /** Name of the bank. */
    @Column(nullable = false, length = 100)
    private String bankName;

    /** The last four characters of the account number, which is all that is kept. */
    @Column(nullable = false, length = 4)
    private String last4;

    /** When the account was added or last changed. */
    @Column(nullable = false)
    private Instant updatedAt;
}
