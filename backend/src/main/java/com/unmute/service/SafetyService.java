package com.unmute.service;

import com.unmute.controller.ApiException;
import com.unmute.dto.SafetyDtos.*;
import com.unmute.mail.Mailer;
import com.unmute.model.*;
import com.unmute.repository.*;
import com.unmute.safety.RateLimiter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Keeping people safe: reporting and blocking the other person in a session, feedback on sessions,
 * the companion pledge, and the admin decisions on reports and companion applications.
 */
@Service
@Transactional
public class SafetyService {

    /** Reports one person may make per day. */
    static final int REPORTS_PER_DAY = 10;

    /** Where accounts are stored. */
    private final UserRepository users;
    /** Where sessions are stored. */
    private final TalkSessionRepository sessions;
    /** Where reports are stored. */
    private final ReportRepository reports;
    /** Where blocks are stored. */
    private final BlockRepository blocks;
    /** Where feedback is stored. */
    private final FeedbackRepository feedback;
    /** Limits how often people can report. */
    private final RateLimiter rateLimiter;
    /** Tells companions about decisions on their application. */
    private final Mailer mailer;
    /** The clock "now" is read from. */
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param users       where accounts are stored
     * @param sessions    where sessions are stored
     * @param reports     where reports are stored
     * @param blocks      where blocks are stored
     * @param feedback    where feedback is stored
     * @param rateLimiter limits how often people can report
     * @param mailer      tells companions about decisions on their application
     * @param clock       the clock "now" is read from
     */
    public SafetyService(UserRepository users, TalkSessionRepository sessions, ReportRepository reports,
                         BlockRepository blocks, FeedbackRepository feedback, RateLimiter rateLimiter,
                         Mailer mailer, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.reports = reports;
        this.blocks = blocks;
        this.feedback = feedback;
        this.rateLimiter = rateLimiter;
        this.mailer = mailer;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- reports and blocks

    /**
     * Reports the other person in a session, and blocks them too if asked. Each person can report a
     * session once.
     *
     * @param username the caller's username
     * @param id       the session
     * @param body     the reason, details and whether to block
     * @throws ApiException 404 if the caller isn't in the session, 409 if it never connected or they
     *                      already reported it, 429 after too many reports in a day
     */
    public void report(String username, Long id, ReportRequest body) {
        User me = user(username);
        TalkSession session = connectedSession(id, me);
        if (reports.existsByReporterAndSession(me, session)) {
            throw ApiException.conflict("You've already reported this session. Thank you.");
        }
        rateLimiter.check("report:" + me.getId(), REPORTS_PER_DAY, Duration.ofDays(1));
        String details = body.details() == null ? null : body.details().trim();
        reports.save(Report.builder()
                .reporter(me)
                .reported(otherPerson(session, me))
                .session(session)
                .reason(body.reason())
                .details(details == null || details.isEmpty() ? null : details)
                .createdAt(Instant.now(clock))
                .status(Report.Status.OPEN)
                .build());
        if (body.alsoBlock()) {
            block(username, id);
        }
    }

    /**
     * Blocks the other person in a session, so the two are never matched again. Blocking twice is harmless.
     *
     * @param username the caller's username
     * @param id       the session
     * @return the block
     * @throws ApiException 404 if the caller isn't in the session, 409 if it never connected
     */
    public BlockView block(String username, Long id) {
        User me = user(username);
        TalkSession session = connectedSession(id, me);
        User other = otherPerson(session, me);
        Block block = blocks.findByBlockerAndBlocked(me, other).orElseGet(() -> blocks.save(Block.builder()
                .blocker(me)
                .blocked(other)
                .label(labelFor(session, me))
                .createdAt(Instant.now(clock))
                .build()));
        return view(block);
    }

    /**
     * Everyone the caller has blocked.
     *
     * @param username the caller's username
     * @return their blocks, newest first
     */
    public List<BlockView> blocks(String username) {
        return blocks.findByBlockerOrderByCreatedAtDesc(user(username)).stream().map(SafetyService::view).toList();
    }

    /**
     * Removes one of the caller's blocks.
     *
     * @param username the caller's username
     * @param blockId  the block
     * @throws ApiException 404 if it isn't one of theirs
     */
    public void unblock(String username, Long blockId) {
        User me = user(username);
        Block block = blocks.findById(blockId)
                .filter(b -> Objects.equals(b.getBlocker().getId(), me.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Not found"));
        blocks.delete(block);
    }

    // ---------------------------------------------------------------- feedback

    /**
     * Records how a session felt to the caller; giving it again replaces it.
     *
     * @param username the caller's username
     * @param id       the session
     * @param body     the rating and comment
     * @throws ApiException 404 if the caller isn't in the session, 409 if it hasn't ended
     */
    public void giveFeedback(String username, Long id, FeedbackRequest body) {
        User me = user(username);
        TalkSession session = participant(id, me);
        if (session.getStatus() != SessionStatus.ENDED) {
            throw ApiException.conflict("You can share how it felt once the session has ended.");
        }
        String comment = body.comment() == null ? null : body.comment().trim();
        Feedback entry = feedback.findBySessionAndAuthor(session, me)
                .orElseGet(() -> Feedback.builder().session(session).author(me).build());
        entry.setFromTalker(isOwner(session, me));
        entry.setRating(body.rating());
        entry.setComment(comment == null || comment.isEmpty() ? null : comment);
        entry.setCreatedAt(Instant.now(clock));
        feedback.save(entry);
    }

    // ---------------------------------------------------------------- companion pledge

    /**
     * Records that a companion took the pledge. An admin reviews them next.
     *
     * @param username the caller's username
     * @throws ApiException 403 for non-companions
     */
    public void pledge(String username) {
        User me = user(username);
        if (!me.isListener()) {
            throw ApiException.forbidden("Only companion accounts take the pledge");
        }
        if (me.getPledgedAt() == null) {
            me.setPledgedAt(Instant.now(clock));
        }
    }

    // ---------------------------------------------------------------- admin

    /**
     * Reports in one status, for admins.
     *
     * @param status "open", "dismissed" or "actioned"
     * @return the reports, oldest first
     * @throws ApiException 400 for an unknown status
     */
    @Transactional(readOnly = true)
    public List<AdminReportView> reports(String status) {
        Report.Status wanted;
        try {
            wanted = Report.Status.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown status");
        }
        return reports.findByStatusOrderByCreatedAtAsc(wanted).stream().map(this::view).toList();
    }

    /**
     * An admin's decision on a report: dismiss it, or suspend the reported account.
     *
     * @param adminUsername the admin's username, recorded on the report
     * @param reportId      the report
     * @param body          the action and a note
     * @return the reviewed report
     * @throws ApiException 404 if there's no such report
     */
    public AdminReportView review(String adminUsername, Long reportId, ReviewRequest body) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found"));
        boolean suspend = "suspend".equals(body.action());
        report.setStatus(suspend ? Report.Status.ACTIONED : Report.Status.DISMISSED);
        report.setReviewedBy(adminUsername);
        report.setReviewedAt(Instant.now(clock));
        report.setReviewNote(body.note() == null || body.note().isBlank() ? null : body.note().trim());
        if (suspend) {
            User reported = report.getReported();
            reported.setSuspended(true);
            reported.setAvailable(false);
        }
        return view(report);
    }

    /**
     * Companion applications in one status, for admins.
     *
     * @param status "pending", "approved" or "declined"
     * @return the applications
     * @throws ApiException 400 for an unknown status
     */
    @Transactional(readOnly = true)
    public List<CompanionApplicationView> companions(String status) {
        CompanionStatus wanted;
        try {
            wanted = CompanionStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown status");
        }
        return users.findByRoleAndCompanionStatusOrderByIdAsc(User.ROLE_LISTENER, wanted).stream()
                .map(u -> new CompanionApplicationView(u.getId(), u.getName(), u.getUsername(), u.getEmail(),
                        u.getLanguages().stream().sorted().toList(), u.getPledgedAt(),
                        u.getCompanionStatus().name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    /**
     * An admin approves or declines a companion, and the companion is emailed the outcome.
     *
     * @param companionId the companion's account id
     * @param approve     true to approve
     * @throws ApiException 404 if there's no such companion, 409 if they haven't taken the pledge
     */
    public void decideCompanion(Long companionId, boolean approve) {
        User companion = users.findById(companionId).filter(User::isListener)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Companion not found"));
        if (approve && companion.getPledgedAt() == null) {
            throw ApiException.conflict("They haven't taken the companion pledge yet");
        }
        companion.setCompanionStatus(approve ? CompanionStatus.APPROVED : CompanionStatus.DECLINED);
        if (!approve) {
            companion.setAvailable(false);
        }
        if (companion.getEmail() != null) {
            mailer.send(companion.getEmail(),
                    approve ? "You're approved as an Unmute companion" : "About your Unmute companion application",
                    approve ? """
                            Hi %s,

                            Welcome aboard. You can now go available on the Listen page and take sessions.

                            Unmute
                            """.formatted(companion.firstName())
                            : """
                            Hi %s,

                            Thank you for applying to be an Unmute companion. We aren't able to approve your
                            application right now.

                            Unmute
                            """.formatted(companion.firstName()));
        }
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Loads the caller's account.
     *
     * @param username the caller's username
     * @return their account
     * @throws ApiException 401 if it no longer exists
     */
    private User user(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    /**
     * Loads a session the caller booked or listened to.
     *
     * @param id the session
     * @param me the caller
     * @return the session
     * @throws ApiException 404 if it doesn't exist or they aren't in it
     */
    private TalkSession participant(Long id, User me) {
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (!isOwner(session, me) && !sameUser(session.getListener(), me)) {
            throw ApiException.notFound();
        }
        return session;
    }

    /**
     * Loads a session the caller was in that had a companion join, so there is another person.
     *
     * @param id the session
     * @param me the caller
     * @return the session
     * @throws ApiException 404 if they aren't in it, 409 if no companion ever joined
     */
    private TalkSession connectedSession(Long id, User me) {
        TalkSession session = participant(id, me);
        if (session.getListener() == null) {
            throw ApiException.conflict("Nobody joined this session");
        }
        return session;
    }

    /**
     * The other person in a session.
     *
     * @param session the session, with a companion
     * @param me      one of its two people
     * @return the other one
     */
    private static User otherPerson(TalkSession session, User me) {
        return isOwner(session, me) ? session.getListener() : session.getOwner();
    }

    /**
     * How the caller knew the other person: a companion's first name, or the name a talker shared.
     *
     * @param session the session
     * @param me      the caller
     * @return the name, or "Anonymous"
     */
    private static String labelFor(TalkSession session, User me) {
        if (isOwner(session, me)) {
            return session.getListener().firstName();
        }
        return session.getDisplayName() == null ? "Anonymous" : session.getDisplayName();
    }

    /**
     * Whether someone booked a session.
     *
     * @param session the session
     * @param me      the person
     * @return true if they're its talker
     */
    private static boolean isOwner(TalkSession session, User me) {
        return sameUser(session.getOwner(), me);
    }

    /**
     * Whether two accounts are the same, comparing ids.
     *
     * @param a one account, may be null
     * @param b the other, may be null
     * @return true if both are present and have the same id
     */
    private static boolean sameUser(User a, User b) {
        return a != null && b != null && Objects.equals(a.getId(), b.getId());
    }

    /**
     * A block as shown back.
     *
     * @param b the block
     * @return its id, label and date
     */
    private static BlockView view(Block b) {
        return new BlockView(b.getId(), b.getLabel(), b.getCreatedAt());
    }

    /**
     * A report as an admin sees it.
     *
     * @param r the report
     * @return the view
     */
    private AdminReportView view(Report r) {
        User reported = r.getReported();
        TalkSession s = r.getSession();
        long minutes = s.getConnectedAt() == null ? 0 : Duration.between(s.getConnectedAt(),
                s.getEndedAt() == null ? Instant.now(clock) : s.getEndedAt()).toMinutes();
        return new AdminReportView(
                r.getId(),
                r.getReason().name().toLowerCase(Locale.ROOT),
                r.getDetails(),
                r.getCreatedAt(),
                r.getStatus().name().toLowerCase(Locale.ROOT),
                isOwner(s, r.getReporter()) ? "talker" : "companion",
                new AdminUserView(reported.getId(), reported.getUsername(), reported.getName(), reported.getRole(),
                        reported.isGuest(), reported.isSuspended(), reports.countByReported(reported)),
                s.getId(),
                s.getLanguage(),
                minutes,
                r.getReviewNote());
    }
}
