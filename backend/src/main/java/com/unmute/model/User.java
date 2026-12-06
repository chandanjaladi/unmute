package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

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
}
