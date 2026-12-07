package com.unmute.repository;

import com.unmute.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.unmute.model.CompanionStatus;

import java.util.List;
import java.util.Optional;

/** Reads and saves user accounts. Spring Data writes the implementation. */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Finds an account by its username.
     *
     * @param username the exact username
     * @return the account, or empty if there is none
     */
    Optional<User> findByUsername(String username);

    /**
     * Accounts of one role with one companion status, for the admin's application list.
     *
     * @param role   the role, normally {@link User#ROLE_LISTENER}
     * @param status the companion status
     * @return the accounts, oldest first
     */
    List<User> findByRoleAndCompanionStatusOrderByIdAsc(String role, CompanionStatus status);

    /**
     * Finds an account by its email address, ignoring case.
     *
     * @param email the email address
     * @return the account, or empty if there is none
     */
    Optional<User> findByEmailIgnoreCase(String email);

    /**
     * Checks whether an email address is already used by any account.
     *
     * @param email the email address
     * @return true if an account has it
     */
    boolean existsByEmail(String email);

    /**
     * Checks whether a username is already taken.
     *
     * @param username the username
     * @return true if an account has it
     */
    boolean existsByUsername(String username);

    /**
     * Checks whether an email address is used by some account other than the given one,
     * for when someone changes their own email.
     *
     * @param email the email address
     * @param id    the account to leave out
     * @return true if another account has it
     */
    boolean existsByEmailAndIdNot(String email, Long id);

    /**
     * Loads an account and locks its row until the transaction ends, so two payouts at once
     * can't both spend the same balance.
     *
     * @param id the account's id
     * @return the locked account, or empty if there is none
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(@Param("id") Long id);
}
