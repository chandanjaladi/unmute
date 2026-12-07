package com.unmute.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

/** Request and response bodies for a companion's earnings and payouts. */
public final class FinanceDtos {

    /** Not instantiable: this class only groups the record types below. */
    private FinanceDtos() {
    }

    /**
     * Adding or replacing a companion's payout account.
     *
     * @param holderName    the name on the account
     * @param bankName      the bank's name
     * @param accountNumber a local account number or IBAN: 6 to 34 letters and digits, spaces and dashes
     *                      allowed. Only its last four characters are stored.
     */
    public record BankAccountRequest(
            @NotBlank(message = "Enter the account holder's name")
            @Size(max = 100, message = "Name must be at most 100 characters")
            String holderName,

            @NotBlank(message = "Enter the bank's name")
            @Size(max = 100, message = "Bank name must be at most 100 characters")
            String bankName,

            @NotBlank(message = "Enter the account number")
            @Pattern(regexp = "^[A-Za-z0-9 -]{6,42}$", message = "Account numbers are 6 to 34 letters and digits")
            String accountNumber) {
    }

    /**
     * A payout account as shown back: never more than the last four characters of the number.
     *
     * @param holderName the name on the account
     * @param bankName   the bank's name
     * @param last4      the last four characters of the account number
     */
    public record BankAccountView(String holderName, String bankName, String last4) {
    }

    /**
     * A transfer from the balance to the bank.
     *
     * @param amountCents how much to send, in cents; at least 100
     */
    public record PayoutRequest(
            @Min(value = 100, message = "Transfers start at $1.00")
            @Max(value = 10_000_000, message = "That's more than a single transfer can be")
            int amountCents) {
    }

    /**
     * A transfer that was made.
     *
     * @param id          the transfer's id
     * @param amountCents how much was sent, in cents
     * @param bankName    the bank it went to
     * @param last4       the last four characters of that account's number
     * @param createdAt   when it was made
     */
    public record PayoutView(Long id, int amountCents, String bankName, String last4, Instant createdAt) {
    }

    /**
     * One finished session and what it earned.
     *
     * @param sessionId       the session's id
     * @param displayName     the name the talker shared, or null for anonymous
     * @param language        the session's language
     * @param minutesListened whole minutes from joining to the end
     * @param endedAt         when it ended
     * @param earningsCents   what the companion earned, in cents
     * @param coveredByUnmute true when it was free for the talker, so Unmute paid the companion
     */
    public record EarningView(Long sessionId, String displayName, String language, int minutesListened,
                              Instant endedAt, int earningsCents, boolean coveredByUnmute) {
    }

    /**
     * Everything the Earnings page shows.
     *
     * @param balanceCents     available to transfer: earned minus transferred, in cents
     * @param totalEarnedCents everything earned so far, in cents
     * @param paidOutCents     everything transferred so far, in cents
     * @param companionPercent the companion's share of the time price, in percent
     * @param bank             the payout account, or null if none yet
     * @param earnings         finished sessions and their earnings, newest first
     * @param payouts          transfers made, newest first
     * @param averageRating    the average of the ratings people gave after talking with them, or null if none yet
     * @param ratingCount      how many ratings that average is from
     */
    public record Finances(long balanceCents, long totalEarnedCents, long paidOutCents, int companionPercent,
                           BankAccountView bank, List<EarningView> earnings, List<PayoutView> payouts,
                           Double averageRating, long ratingCount) {
    }

    /**
     * A notification as shown in the bell.
     *
     * @param id            the notification's id
     * @param kind          what happened, such as "asked_for_you"
     * @param sessionId     the session it is about, or null
     * @param talkerName    the name the talker shared, or null for anonymous
     * @param language      the session's language
     * @param minutes       how long the session is booked for
     * @param earningsCents what the companion would earn for it, in cents
     * @param createdAt     when the notification was created
     * @param read          whether the person has opened their notifications since
     * @param stillWaiting  whether the talker is still waiting for this companion
     */
    public record NotificationView(Long id, String kind, Long sessionId, String talkerName, String language,
                                   int minutes, int earningsCents, Instant createdAt, boolean read,
                                   boolean stillWaiting) {
    }
}
