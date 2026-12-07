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
