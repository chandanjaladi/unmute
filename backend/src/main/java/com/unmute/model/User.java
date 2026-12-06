package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "password")
@Table(name = "users")
public class User {

    public static final String ROLE_SPEAKER = "speaker";
    public static final String ROLE_LISTENER = "listener";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(unique = true)
    private String email;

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

    public boolean isListener() {
        return ROLE_LISTENER.equals(role);
    }

    /** First name only: what a talker sees of their companion. */
    public String firstName() {
        String full = name == null || name.isBlank() ? username : name.trim();
        return full.split("\\s+")[0];
    }
}
