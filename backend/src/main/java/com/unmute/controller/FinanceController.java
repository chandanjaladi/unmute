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

    private final FinanceService service;

    public FinanceController(FinanceService service) {
        this.service = service;
    }

    @GetMapping("/finances")
    public Finances finances(Authentication auth) {
        return service.finances(auth.getName());
    }

    @PutMapping("/bank-account")
    public BankAccountView saveBank(@Valid @RequestBody BankAccountRequest body, Authentication auth) {
        return service.saveBank(auth.getName(), body);
    }

    @PostMapping("/payouts")
    @ResponseStatus(HttpStatus.CREATED)
    public PayoutView transfer(@Valid @RequestBody PayoutRequest body, Authentication auth) {
        return service.transfer(auth.getName(), body.amountCents());
    }
}
