package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Someone blocking a person they had a session with: the two are never matched again. Lombok writes
 * the getters, setters, constructors and builder.
 */
@Entity
@Table(name = "blocks",
        uniqueConstraints = @UniqueConstraint(name = "uk_block_once", columnNames = {"blocker_id", "blocked_id"}))
@Getter
@Setter
@Builder
@AllArgsConstructor
public class Block {

    /** Creates an empty block, for JPA when it loads one from the database. Code uses the builder. */
    public Block() {
    }

    /** Database id. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Who blocked. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blocker_id", nullable = false)
    private User blocker;

    /** Who was blocked. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blocked_id", nullable = false)
    private User blocked;

    /**
     * The blocked person as the blocker knew them: a companion's first name, or the name a talker
     * shared ("Anonymous" if none). Nothing more is ever shown.
     */
    @Column(nullable = false, length = 40)
    private String label;

    /** When they were blocked. */
    @Column(nullable = false)
    private Instant createdAt;
}
