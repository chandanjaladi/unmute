package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * One browser that agreed to receive push alerts for an account, as the browser's push service
 * described it. Lombok writes the getters, setters, constructors and builder.
 */
@Entity
@Table(name = "push_subscriptions")
@Getter
@Setter
@Builder
@AllArgsConstructor
public class PushSubscription {

    /** Creates an empty subscription, for JPA when it loads one from the database. Code uses the builder. */
    public PushSubscription() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Whose alerts these are. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** The push service address for this browser; unique per browser. */
    @Column(nullable = false, unique = true, length = 1000)
    private String endpoint;

    /** The browser's public key (P-256, base64url), used to encrypt alerts so only it can read them. */
    @Column(nullable = false, length = 200)
    private String p256dh;

    /** The browser's shared secret (base64url), also used for encryption. */
    @Column(nullable = false, length = 100)
    private String auth;

    /** When the browser subscribed. */
    @Column(nullable = false)
    private Instant createdAt;
}
