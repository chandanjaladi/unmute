package com.unmute.dto;

import com.unmute.model.TalkSession;
import jakarta.validation.constraints.*;

import java.time.Instant;

/** Request and response bodies for {@code /api/sessions}. */
public final class SessionDtos {

    private SessionDtos() {
    }

    public record StartSessionRequest(
            @NotBlank(message = "Language is required")
            @Size(max = 40, message = "Language is too long")
            String language,

            @Min(value = 5, message = "Sessions are 5 to 60 minutes")
            @Max(value = 60, message = "Sessions are 5 to 60 minutes")
            int minutes,

            // Letters (any script) and single spaces only; blank means anonymous.
            @Size(max = 40, message = "Name must be at most 40 characters")
            @Pattern(regexp = "^$|^[\\p{L}\\p{M}]+( [\\p{L}\\p{M}]+)*$",
                    message = "Name can only contain letters and spaces")
            String displayName) {
    }

    public record ExtendSessionRequest(
            @Min(value = 5, message = "You can add 5 to 30 minutes")
            @Max(value = 30, message = "You can add 5 to 30 minutes")
            int minutes) {
    }

    public record SessionResponse(Long id, String language, int minutes, String displayName,
                                  Instant startedAt, Instant endedAt, int amountCents,
                                  boolean refunded, boolean active) {
        public static SessionResponse from(TalkSession s) {
            return new SessionResponse(s.getId(), s.getLanguage(), s.getMinutes(), s.getDisplayName(),
                    s.getStartedAt(), s.getEndedAt(), s.getAmountCents(), s.isRefunded(), s.isActive());
        }
    }
}
