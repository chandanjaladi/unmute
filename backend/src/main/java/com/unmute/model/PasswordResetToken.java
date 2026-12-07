package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * A password reset link that was emailed. Only a SHA-256 hash of the token is stored, so someone who
 * reads the database can't use the links. Each works once, for an hour. Lombok writes the getters,
 * setters, constructors and builder.
 */
@Entity
@Table(name = "password_reset_tokens", indexes = @Index(name = "idx_reset_token_hash", columnList = "tokenHash"))
@Getter
@Setter
@Builder
@AllArgsConstructor
public class PasswordResetToken {

    /** Creates an empty token, for JPA when it loads one from the database. Code uses the builder. */
    public PasswordResetToken() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The account the link resets. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** SHA-256 of the token in the link, hex-encoded. */
    @Column(nullable = false, length = 64, unique = true)
    private String tokenHash;

    /** When the link stops working. */
    @Column(nullable = false)
    private Instant expiresAt;

    /** When the link was used; null while unused. */
    private Instant usedAt;
}
