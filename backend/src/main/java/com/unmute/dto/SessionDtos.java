package com.unmute.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Request and response bodies for {@code /api/sessions} and {@code /api/listener}. */
public final class SessionDtos {

    /** Not instantiable: this class only groups the record types below. */
    private SessionDtos() {
    }

    /**
     * Booking a session.
     *
     * @param language    the language to talk in, such as "Telugu"
     * @param minutes     how long, 5 to 60
     * @param displayName the name to share with the companion: letters (any script) and single spaces;
     *                    blank or null to stay anonymous
     * @param companionId "talk to them again": the id of a companion you've talked with before; null for anyone
     */
    public record StartSessionRequest(
            @NotBlank(message = "Language is required")
            @Size(max = 40, message = "Language is too long")
            String language,

            @Min(value = 5, message = "Sessions are 5 to 60 minutes")
            @Max(value = 60, message = "Sessions are 5 to 60 minutes")
            int minutes,

            @Size(max = 40, message = "Name must be at most 40 characters")
            @Pattern(regexp = "^$|^[\\p{L}\\p{M}]+( [\\p{L}\\p{M}]+)*$",
                    message = "Name can only contain letters and spaces")
            String displayName,

            Long companionId) {
    }

    /**
     * The talker asking for more time.
     *
     * @param minutes how many minutes to add, 5 to 30
     */
    public record ExtendSessionRequest(
            @Min(value = 5, message = "You can add 5 to 30 minutes")
            @Max(value = 30, message = "You can add 5 to 30 minutes")
            int minutes) {
    }

    /**
     * The companion's answer to a request for more time.
     *
     * @param accept true to add the time, false to decline
     */
    public record ExtensionDecision(@NotNull(message = "Say whether you accept") Boolean accept) {
    }

    /**
     * A companion as a talker sees them.
     *
     * @param id     the companion's account id, used to ask for them again
     * @param name   their first name only
     * @param online whether they're available and their Listen page checked in recently
     */
    public record CompanionView(Long id, String name, boolean online) {
    }

    /**
     * The companion's latest answer to a request for more time.
     *
     * @param minutes  how many minutes were asked for
     * @param accepted whether they said yes
     */
    public record ExtensionView(int minutes, boolean accepted) {
    }

    /**
     * A session as one of its two people sees it. Companions never see who the talker is beyond the
     * name they shared, and talkers only see their companion's first name.
     *
     * @param id                   the session id
     * @param status               "waiting", "active", "ended" or "cancelled"
     * @param role                 the viewer's side: "talker" or "companion"
     * @param language             the session's language
     * @param minutes              minutes booked, including accepted extra time
     * @param bookedMinutes        minutes booked at checkout; the free rule is measured against this
     * @param displayName          the name the talker shared, or null for anonymous
     * @param requestedAt          when it was booked
     * @param connectedAt          when a companion joined and the clock started; null while waiting
     * @param endedAt              when it ended or was cancelled; null while open
     * @param endedBy              who ended it: "talker", "companion" or "time"; null while open
     * @param amountCents          what it costs the talker, in cents
     * @param refunded             true when nothing is charged
     * @param freeSeconds          how long the free window is, in seconds
     * @param companion            talker only: the companion who joined, or null
     * @param requestedCompanion   talker only: the companion asked for by name, or null
     * @param requestDeclined      talker only: whether that companion said no
     * @param pendingExtension     minutes of extra time waiting for the companion's answer, or null
     * @param lastExtension        the latest answered request for more time, or null
     * @param earningsCents        companion only: what this session pays them (booked so far, or final once ended)
     * @param pendingEarningsCents companion only: what saying yes to the pending request would add
     * @param myRating             the viewer's own rating of the session (1 to 5), or null if not given
     * @param serverNow            the server's clock, so screens can count down without trusting the device's time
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
            Integer earningsCents,
            Integer pendingEarningsCents,
            Integer myRating,
            Instant serverNow) {
    }

    // ---- Companion side ----

    /**
     * A companion going available or away, and the languages they listen in.
     *
     * @param available true to receive requests
     * @param languages the languages they can listen in; at least one when available
     */
    public record AvailabilityRequest(
            @NotNull(message = "Say whether you're available") Boolean available,
            @Size(max = 40, message = "Too many languages") Set<@NotBlank @Size(max = 40) String> languages) {
    }

    /**
     * A companion's saved availability.
     *
     * @param available whether they receive requests
     * @param languages the languages they listen in, sorted
     */
    public record AvailabilityView(boolean available, Set<String> languages) {
    }

    /**
     * A waiting request, as shown to a companion who could take it.
     *
     * @param id            the session id, used to accept or decline
     * @param language      the session's language
     * @param minutes       how long it's booked for
     * @param displayName   the name the talker shared, or null for anonymous
     * @param requestedAt   when it was booked
     * @param direct        true if the talker asked for this companion by name
     * @param earningsCents what the companion earns for the booked time, in cents
     */
    public record RequestView(Long id, String language, int minutes, String displayName,
                              Instant requestedAt, boolean direct, int earningsCents) {
    }

    /**
     * Everything the Listen page shows.
     *
     * @param available       whether the companion is available
     * @param languages       the languages they listen in
     * @param activeSessionId the session they're in right now, or null
     * @param requests        the requests they may take, oldest first
     */
    public record ListenerDashboard(boolean available, Set<String> languages, Long activeSessionId,
                                    List<RequestView> requests) {
    }
}
