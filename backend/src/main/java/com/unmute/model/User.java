package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * An account: someone who talks, or a companion who listens. Lombok writes the getters, setters,
 * constructors and builder.
 */
@Entity
@Getter
@Setter
@AllArgsConstructor
@Builder
@ToString(exclude = "password")
@Table(name = "users")
public class User {

    /** Creates an empty User, for JPA when it loads one from the database. Code uses the builder. */
    public User() {
        this.languages = new HashSet<>();
    }

    /** The role of accounts for people who want to talk. */
    public static final String ROLE_SPEAKER = "speaker";
    /** The role of companion accounts, for people who listen. */
    public static final String ROLE_LISTENER = "listener";

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Full name, as entered at sign-up. */
    private String name;

    /** Email address; no two accounts share one. */
    @Column(unique = true)
    private String email;

    /** Login name; no two accounts share one. */
    @Column(unique = true)
    private String username;

    /** BCrypt hash, never the raw password. */
    private String password;

    /** {@link #ROLE_SPEAKER} or {@link #ROLE_LISTENER}. */
    private String role;

    // ---- Companions (listeners) only. Nullable so older rows stay valid. ----

    /** Switched on from the Listen page: open to new requests. */
    private Boolean available;

    /** Last time the Listen page checked in. Silent for long enough means offline. */
    private Instant lastSeenAt;

    /** Languages the companion is happy to talk in. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_languages", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "language", length = 40)
    @Builder.Default
    private Set<String> languages = new HashSet<>();

    // ---- Added for guests, terms, safety and alerts. Nullable so older rows stay valid. ----

    /** A guest account, made by "Continue as a guest": no email, no password anyone knows. */
    private Boolean guest;

    /** When the person agreed to the Terms and the Privacy policy. */
    private Instant termsAcceptedAt;

    /** Suspended by an admin after a report: can't log in or use the app. */
    private Boolean suspended;

    /**
     * Companions only: where their application is. Null on companions from before approval existed,
     * who count as approved.
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private CompanionStatus companionStatus;

    /** Companions only: when they took the companion pledge. */
    private Instant pledgedAt;

    /** Companions only: email them when someone asks for them while they're away. */
    private Boolean emailAlerts;

    /**
     * Whether this is a guest account.
     *
     * @return true for guests
     */
    public boolean isGuest() {
        return Boolean.TRUE.equals(guest);
    }

    /**
     * Whether an admin has suspended this account.
     *
     * @return true if suspended
     */
    public boolean isSuspended() {
        return Boolean.TRUE.equals(suspended);
    }

    /**
     * Whether this companion may take sessions: approved, or from before approval existed.
     *
     * @return true for approved companions; false for everyone else
     */
    public boolean isApprovedCompanion() {
        return isListener() && (companionStatus == null || companionStatus == CompanionStatus.APPROVED);
    }

    /**
     * Whether this is a companion account.
     *
     * @return true for companions
     */
    public boolean isListener() {
        return ROLE_LISTENER.equals(role);
    }

    /**
     * The first name only: all a talker sees of their companion.
     *
     * @return the first word of the name, or the username if there is no name
     */
    public String firstName() {
        String full = name == null || name.isBlank() ? username : name.trim();
        return full.split("\\s+")[0];
    }
}
