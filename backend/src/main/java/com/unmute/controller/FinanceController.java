package com.unmute.controller;

import com.unmute.dto.FinanceDtos.*;
import com.unmute.service.FinanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** A companion's earnings, bank account and transfers. Companion accounts only (see SecurityConfig). */
@RestController
@RequestMapping("/api/listener")
public class FinanceController {

    /** The money rules. */
    private final FinanceService service;

    /**
     * Creates the controller.
     *
     * @param service the money rules
     */
    public FinanceController(FinanceService service) {
        this.service = service;
    }

    /**
     * {@code GET /api/listener/finances}: everything the Earnings page shows.
     *
     * @param auth the logged-in caller
     * @return balance, totals, bank account, earnings and transfers
     */
    @GetMapping("/finances")
    public Finances finances(Authentication auth) {
        return service.finances(auth.getName());
    }

    /**
     * {@code PUT /api/listener/bank-account}: adds or replaces the payout account.
     *
     * @param body the account details; only the last four characters of the number are kept
     * @param auth the logged-in caller
     * @return the saved account, masked
     */
    @PutMapping("/bank-account")
    public BankAccountView saveBank(@Valid @RequestBody BankAccountRequest body, Authentication auth) {
        return service.saveBank(auth.getName(), body);
    }

    /**
     * {@code POST /api/listener/payouts}: transfers part or all of the balance to the bank.
     * A demo: recorded, but no money moves.
     *
     * @param body how much to send
     * @param auth the logged-in caller
     * @return the transfer (201 Created)
     */
    @PostMapping("/payouts")
    @ResponseStatus(HttpStatus.CREATED)
    public PayoutView transfer(@Valid @RequestBody PayoutRequest body, Authentication auth) {
        return service.transfer(auth.getName(), body.amountCents());
    }
}
