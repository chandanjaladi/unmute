package com.unmute.repository;

import com.unmute.model.Block;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Reads and saves blocks. Spring Data writes the implementation. */
public interface BlockRepository extends JpaRepository<Block, Long> {

    /**
     * Everyone a person has blocked.
     *
     * @param blocker the person
     * @return their blocks, newest first
     */
    List<Block> findByBlockerOrderByCreatedAtDesc(User blocker);

    /**
     * Finds one block.
     *
     * @param blocker who blocked
     * @param blocked who was blocked
     * @return the block, or empty if there is none
     */
    Optional<Block> findByBlockerAndBlocked(User blocker, User blocked);

    /**
     * Whether either of two people has blocked the other.
     *
     * @param a one person
     * @param b the other
     * @return true if there's a block in either direction
     */
    @Query("""
            select count(b) > 0 from Block b
            where (b.blocker = :a and b.blocked = :b) or (b.blocker = :b and b.blocked = :a)""")
    boolean existsBetween(@Param("a") User a, @Param("b") User b);
}
