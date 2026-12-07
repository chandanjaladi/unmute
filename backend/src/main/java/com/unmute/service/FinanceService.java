package com.unmute.service;

import com.unmute.controller.ApiException;
import com.unmute.dto.FinanceDtos.*;
import com.unmute.model.BankAccount;
import com.unmute.model.Payout;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.repository.BankAccountRepository;
import com.unmute.repository.FeedbackRepository;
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

    /** Where accounts are stored. */
    private final UserRepository users;
    /** Where sessions, and so earnings, are stored. */
    private final TalkSessionRepository sessions;
    /** Where payout accounts are stored. */
    private final BankAccountRepository banks;
    /** Where transfers are stored. */
    private final PayoutRepository payouts;
    /** Where feedback is stored, for the companion's rating. */
    private final FeedbackRepository feedback;
    /** The clock "now" is read from. */
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param users    where accounts are stored
     * @param sessions where sessions (and so earnings) are stored
     * @param banks    where payout accounts are stored
     * @param payouts  where transfers are stored
     * @param feedback where feedback is stored, for the companion's rating
     * @param clock    the clock "now" is read from
     */
    public FinanceService(UserRepository users, TalkSessionRepository sessions, BankAccountRepository banks,
                          PayoutRepository payouts, FeedbackRepository feedback, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.banks = banks;
        this.payouts = payouts;
        this.feedback = feedback;
        this.clock = clock;
    }

    /**
     * Everything the Earnings page shows. The balance is worked out from the ledger: earned minus transferred.
     *
     * @param username the caller's username
     * @return balance, totals, bank account, earnings, transfers and their rating
     * @throws ApiException 403 for non-companions
     */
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
                payouts.findByListenerOrderByCreatedAtDesc(me).stream().map(FinanceService::view).toList(),
                feedback.averageForCompanion(me),
                feedback.countForCompanion(me));
    }

    /**
     * Adds or replaces the payout account. Spaces and dashes are removed from the number, and only
     * its last four characters are kept.
     *
     * @param username the caller's username
     * @param body     the account details
     * @return the saved account, masked
     * @throws ApiException 403 for non-companions, 400 if the number isn't 6 to 34 letters and digits
     */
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

    /**
     * Transfers part or all of the balance to the bank account on file. The companion's row is locked
     * while this runs, so two transfers at once can't both spend the same money. A demo: recorded, but
     * no money moves.
     *
     * @param username the caller's username
     * @param amountCents how much to send, in cents
     * @return the transfer
     * @throws ApiException 403 for non-companions, 400 if there's no bank account or not enough balance
     */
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

    /**
     * Loads the caller's account and checks it's a companion account.
     *
     * @param username the caller's username
     * @return their account
     * @throws ApiException 401 if the account no longer exists, 403 if it isn't a companion account
     */
    private User listener(String username) {
        User me = users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
        if (!me.isListener()) {
            throw ApiException.forbidden("Only companion accounts have earnings");
        }
        return me;
    }

    /**
     * A payout account as shown back.
     *
     * @param a the account
     * @return its holder, bank and last four characters
     */
    private static BankAccountView view(BankAccount a) {
        return new BankAccountView(a.getHolderName(), a.getBankName(), a.getLast4());
    }

    /**
     * A transfer as shown back.
     *
     * @param p the transfer
     * @return its details
     */
    private static PayoutView view(Payout p) {
        return new PayoutView(p.getId(), p.getAmountCents(), p.getBankName(), p.getLast4(), p.getCreatedAt());
    }

    /**
     * What one finished session earned.
     *
     * @param s the finished session
     * @return its earnings line for the Earnings page
     */
    private static EarningView earning(TalkSession s) {
        int minutes = s.getConnectedAt() == null || s.getEndedAt() == null ? 0
                : (int) Duration.between(s.getConnectedAt(), s.getEndedAt()).toMinutes();
        return new EarningView(s.getId(), s.getDisplayName(), s.getLanguage(), minutes, s.getEndedAt(),
                s.getCompanionEarningsCents() == null ? 0 : s.getCompanionEarningsCents(), s.isRefunded());
    }
}
