package com.unmute.service;

import com.unmute.controller.ApiException;
import com.unmute.dto.FinanceDtos.*;
import com.unmute.model.BankAccount;
import com.unmute.model.Payout;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.repository.BankAccountRepository;
import com.unmute.repository.PayoutRepository;
import com.unmute.repository.TalkSessionRepository;
import com.unmute.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * A companion's money: what they've earned, their bank account, and transfers to it.
 * The balance is always worked out from the ledger (earned minus paid out), never stored.
 * Transfers are a demo: they're recorded, but no money moves until a payout provider is added.
 */
@Service
@Transactional
public class FinanceService {

    private final UserRepository users;
    private final TalkSessionRepository sessions;
    private final BankAccountRepository banks;
    private final PayoutRepository payouts;
    private final Clock clock;

    public FinanceService(UserRepository users, TalkSessionRepository sessions, BankAccountRepository banks,
                          PayoutRepository payouts, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.banks = banks;
        this.payouts = payouts;
        this.clock = clock;
    }

    public Finances finances(String username) {
        User me = listener(username);
        long earned = sessions.totalEarned(me);
        long paid = payouts.totalPaidOut(me);
        return new Finances(
                earned - paid,
                earned,
                paid,
                Pricing.COMPANION_PERCENT,
                banks.findByOwner(me).map(FinanceService::view).orElse(null),
                sessions.findEarnings(me).stream().map(FinanceService::earning).toList(),
                payouts.findByListenerOrderByCreatedAtDesc(me).stream().map(FinanceService::view).toList());
    }

    /** Adds or replaces the payout account. Only the last four characters of the number are kept. */
    public BankAccountView saveBank(String username, BankAccountRequest body) {
        User me = listener(username);
        String number = body.accountNumber().replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (number.length() < 6 || number.length() > 34) {
            throw ApiException.badRequest("Account numbers are 6 to 34 letters and digits");
        }
        BankAccount account = banks.findByOwner(me).orElseGet(() -> BankAccount.builder().owner(me).build());
        account.setHolderName(body.holderName().trim());
        account.setBankName(body.bankName().trim());
        account.setLast4(number.substring(number.length() - 4));
        account.setUpdatedAt(Instant.now(clock));
        return view(banks.save(account));
    }

    public PayoutView transfer(String username, int amountCents) {
        User me = listener(username);
        // Lock the companion's row so two transfers at once can't both spend the same balance.
        users.lockById(me.getId());
        BankAccount bank = banks.findByOwner(me)
                .orElseThrow(() -> ApiException.badRequest("Add a bank account first"));
        long balance = sessions.totalEarned(me) - payouts.totalPaidOut(me);
        if (amountCents > balance) {
            throw ApiException.badRequest("That's more than your balance");
        }
        Payout payout = payouts.save(Payout.builder()
                .listener(me)
                .amountCents(amountCents)
                .bankName(bank.getBankName())
                .last4(bank.getLast4())
                .createdAt(Instant.now(clock))
                .build());
        return view(payout);
    }

    private User listener(String username) {
        User me = users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
        if (!me.isListener()) {
            throw ApiException.forbidden("Only companion accounts have earnings");
        }
        return me;
    }

    private static BankAccountView view(BankAccount a) {
        return new BankAccountView(a.getHolderName(), a.getBankName(), a.getLast4());
    }

    private static PayoutView view(Payout p) {
        return new PayoutView(p.getId(), p.getAmountCents(), p.getBankName(), p.getLast4(), p.getCreatedAt());
    }

    private static EarningView earning(TalkSession s) {
        int minutes = (int) Duration.between(s.getConnectedAt(), s.getEndedAt()).toMinutes();
        return new EarningView(s.getId(), s.getDisplayName(), s.getLanguage(), minutes, s.getEndedAt(),
                s.getCompanionEarningsCents() == null ? 0 : s.getCompanionEarningsCents(), s.isRefunded());
    }
}
