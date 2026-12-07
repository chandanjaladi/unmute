package com.unmute.repository;

import com.unmute.model.PasswordResetToken;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

/** Reads and saves password reset links. Spring Data writes the implementation. */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    /**
     * Finds a link by the hash of its token.
     *
     * @param tokenHash SHA-256 of the token, hex-encoded
     * @return the link, or empty if there is none
     */
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /**
     * Uses up every unused link for an account, so only the newest one (or none) works.
     *
     * @param user the account
     * @param now  the time to record as when they were used
     * @return how many links were used up
     */
    @Modifying
    @Query("update PasswordResetToken t set t.usedAt = :now where t.user = :user and t.usedAt is null")
    int useUpAll(@Param("user") User user, @Param("now") Instant now);
}
