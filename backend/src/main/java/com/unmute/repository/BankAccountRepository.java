package com.unmute.repository;

import com.unmute.model.BankAccount;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Reads and saves companions' payout bank accounts. Spring Data writes the implementation. */
public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {

    /**
     * Finds the bank account a companion has on file.
     *
     * @param owner the companion
     * @return their bank account, or empty if they haven't added one
     */
    Optional<BankAccount> findByOwner(User owner);
}
