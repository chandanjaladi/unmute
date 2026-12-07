package com.unmute.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Request and response bodies for {@code /api/sessions} and {@code /api/listener}. */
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
            String displayName,

            /** "Talk to them again": a companion you've talked with before. Optional. */
            Long companionId) {
    }

    public record ExtendSessionRequest(
            @Min(value = 5, message = "You can add 5 to 30 minutes")
            @Max(value = 30, message = "You can add 5 to 30 minutes")
            int minutes) {
    }

    public record ExtensionDecision(@NotNull(message = "Say whether you accept") Boolean accept) {
    }

    /** A companion as a talker sees them: first name only. */
    public record CompanionView(Long id, String name, boolean online) {
    }

    public record ExtensionView(int minutes, boolean accepted) {
    }

    /**
     * A session as one of its two people sees it. {@code role} is the viewer's side:
     * "talker" or "companion". Companions never see who the talker is beyond the name they shared,
     * and talkers only see their companion's first name.
     */
    public record SessionView(
            Long id,
            String status,
            String role,
            String language,
            int minutes,
            int bookedMinutes,
            String displayName,
            Instant requestedAt,
            Instant connectedAt,
            Instant endedAt,
            String endedBy,
            int amountCents,
            boolean refunded,
            long freeSeconds,
            CompanionView companion,
            CompanionView requestedCompanion,
            boolean requestDeclined,
            Integer pendingExtension,
            ExtensionView lastExtension,
            /** Companion only: what this session pays them (so far booked, or final once ended). */
            Integer earningsCents,
            /** Companion only: what saying yes to the pending request for more time would add. */
            Integer pendingEarningsCents,
            /** The server's clock, so screens can count down without trusting the device's time. */
            Instant serverNow) {
    }

    // ---- Companion side ----

    public record AvailabilityRequest(
            @NotNull(message = "Say whether you're available") Boolean available,
            @Size(max = 40, message = "Too many languages") Set<@NotBlank @Size(max = 40) String> languages) {
    }

    public record AvailabilityView(boolean available, Set<String> languages) {
    }

    /** A waiting request, as shown to a companion who could take it. */
    public record RequestView(Long id, String language, int minutes, String displayName,
                              Instant requestedAt, boolean direct, int earningsCents) {
    }

    public record ListenerDashboard(boolean available, Set<String> languages, Long activeSessionId,
                                    List<RequestView> requests) {
    }
}
