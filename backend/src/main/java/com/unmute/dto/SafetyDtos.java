package com.unmute.dto;

import com.unmute.model.Report;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

/** Request and response bodies for reports, blocks, feedback and the admin review pages. */
public final class SafetyDtos {

    /** Not instantiable: this class only groups the record types below. */
    private SafetyDtos() {
    }

    /**
     * Reporting the other person in a session.
     *
     * @param reason    why
     * @param details   what happened, up to 1000 characters; may be empty
     * @param alsoBlock true to block them as well
     */
    public record ReportRequest(
            @NotNull(message = "Choose a reason") Report.Reason reason,
            @Size(max = 1000, message = "Please keep it under 1000 characters") String details,
            boolean alsoBlock) {
    }

    /**
     * Rating how a session felt.
     *
     * @param rating  1 (not good) to 5 (really helped)
     * @param comment anything else, up to 500 characters; may be empty
     */
    public record FeedbackRequest(
            @Min(value = 1, message = "Choose how it felt") @Max(value = 5, message = "Choose how it felt") int rating,
            @Size(max = 500, message = "Please keep it under 500 characters") String comment) {
    }

    /**
     * Someone you've blocked, as you knew them.
     *
     * @param id        the block's id, to unblock
     * @param label     their name as you knew them, or "Anonymous"
     * @param createdAt when you blocked them
     */
    public record BlockView(Long id, String label, Instant createdAt) {
    }

    /**
     * Taking the companion pledge.
     *
     * @param agree must be true
     */
    public record PledgeRequest(@AssertTrue(message = "Please agree to the pledge") boolean agree) {
    }

    /**
     * An account as an admin sees it on the review pages.
     *
     * @param id          the account's id
     * @param username    username
     * @param name        full name
     * @param role        "speaker" or "listener"
     * @param guest       true for guest accounts
     * @param suspended   whether it's suspended
     * @param reportCount how many times it has been reported in total
     */
    public record AdminUserView(Long id, String username, String name, String role, boolean guest,
                                boolean suspended, long reportCount) {
    }

    /**
     * A report as an admin sees it.
     *
     * @param id              the report's id
     * @param reason          why
     * @param details         what happened, in the reporter's words
     * @param createdAt       when it was reported
     * @param status          "open", "dismissed" or "actioned"
     * @param reporterRole    "talker" or "companion": which side reported
     * @param reported        the reported account
     * @param sessionId       the session it happened in
     * @param sessionLanguage the session's language
     * @param minutesTogether whole minutes the two were connected
     * @param reviewNote      the admin's note, once reviewed
     */
    public record AdminReportView(Long id, String reason, String details, Instant createdAt, String status,
                                  String reporterRole, AdminUserView reported, Long sessionId,
                                  String sessionLanguage, long minutesTogether, String reviewNote) {
    }

    /**
     * An admin's decision on a report.
     *
     * @param action "dismiss" (no action) or "suspend" (suspend the reported account)
     * @param note   why, up to 1000 characters; may be empty
     */
    public record ReviewRequest(
            @NotBlank(message = "Choose what to do")
            @Pattern(regexp = "dismiss|suspend", message = "Choose dismiss or suspend") String action,
            @Size(max = 1000, message = "Please keep the note under 1000 characters") String note) {
    }

    /**
     * A companion application as an admin sees it.
     *
     * @param id        the companion's account id
     * @param name      full name
     * @param username  username
     * @param email     email address, to contact them
     * @param languages the languages they listen in
     * @param pledgedAt when they took the pledge; null if they haven't yet
     * @param status    "pending", "approved" or "declined"
     */
    public record CompanionApplicationView(Long id, String name, String username, String email,
                                           List<String> languages, Instant pledgedAt, String status) {
    }

    /**
     * An admin's decision on a companion application.
     *
     * @param approve true to approve, false to decline
     */
    public record CompanionDecision(@NotNull(message = "Choose approve or decline") Boolean approve) {
    }
}
