package com.unmute.repository;

import com.unmute.model.BankAccount;
import com.unmute.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {
    Optional<BankAccount> findByOwner(User owner);
}
