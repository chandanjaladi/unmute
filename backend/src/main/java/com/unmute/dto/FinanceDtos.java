package com.unmute.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

/** Request and response bodies for a companion's earnings and payouts. */
public final class FinanceDtos {

    private FinanceDtos() {
    }

    public record BankAccountRequest(
            @NotBlank(message = "Enter the account holder's name")
            @Size(max = 100, message = "Name must be at most 100 characters")
            String holderName,

            @NotBlank(message = "Enter the bank's name")
            @Size(max = 100, message = "Bank name must be at most 100 characters")
            String bankName,

            // Local account numbers and IBANs: letters and digits, spaces and dashes allowed.
            @NotBlank(message = "Enter the account number")
            @Pattern(regexp = "^[A-Za-z0-9 -]{6,42}$", message = "Account numbers are 6 to 34 letters and digits")
            String accountNumber) {
    }

    /** Never more than the last four characters of the number. */
    public record BankAccountView(String holderName, String bankName, String last4) {
    }

    public record PayoutRequest(
            @Min(value = 100, message = "Transfers start at $1.00")
            @Max(value = 10_000_000, message = "That's more than a single transfer can be")
            int amountCents) {
    }

    public record PayoutView(Long id, int amountCents, String bankName, String last4, Instant createdAt) {
    }

    /** One finished session and what it earned. */
    public record EarningView(Long sessionId, String displayName, String language, int minutesListened,
                              Instant endedAt, int earningsCents, boolean coveredByUnmute) {
    }

    public record Finances(long balanceCents, long totalEarnedCents, long paidOutCents, int companionPercent,
                           BankAccountView bank, List<EarningView> earnings, List<PayoutView> payouts) {
    }

    public record NotificationView(Long id, String kind, Long sessionId, String talkerName, String language,
                                   int minutes, int earningsCents, Instant createdAt, boolean read,
                                   boolean stillWaiting) {
    }
}
