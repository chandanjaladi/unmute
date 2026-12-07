package com.unmute.service;

import com.unmute.controller.ApiException;
import com.unmute.dto.SessionDtos.*;
import com.unmute.model.Notification;
import com.unmute.model.SessionStatus;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.repository.BlockRepository;
import com.unmute.repository.FeedbackRepository;
import com.unmute.repository.NotificationRepository;
import com.unmute.repository.TalkSessionRepository;
import com.unmute.repository.UserRepository;
import com.unmute.safety.RateLimiter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/**
 * The rules of a session, shared by the talker's and the companion's endpoints.
 *
 * Both screens poll, so "online" and "still waiting" are judged by when each side last checked in.
 */
@Service
@Transactional
public class SessionService {

    /** A screen that hasn't checked in for this long is treated as gone. */
    public static final Duration PRESENCE_TIMEOUT = Duration.ofSeconds(30);

    /** No session runs longer than this, extensions included. */
    public static final int MAX_TOTAL_MINUTES = 120;

    /** Sessions one talker may book per hour. */
    static final int BOOKINGS_PER_HOUR = 30;

    /** Where sessions are stored. */
    private final TalkSessionRepository sessions;
    /** Where accounts are stored. */
    private final UserRepository users;
    /** Where notifications are stored. */
    private final NotificationRepository notifications;
    /** Where blocks are stored, so blocked pairs are never matched. */
    private final BlockRepository blocks;
    /** Where feedback is stored, to show people their own rating. */
    private final FeedbackRepository feedback;
    /** Limits how often talkers can book. */
    private final RateLimiter rateLimiter;
    /** Tells away companions they were asked for, beyond the in-app bell. */
    private final AwayAlerts awayAlerts;
    /** The clock "now" is read from. */
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param sessions      where sessions are stored
     * @param users         where accounts are stored
     * @param notifications where notifications are stored
     * @param blocks        where blocks are stored
     * @param feedback      where feedback is stored
     * @param rateLimiter   limits how often talkers can book
     * @param awayAlerts    tells away companions they were asked for, by push and email
     * @param clock         the clock "now" is read from
     */
    public SessionService(TalkSessionRepository sessions, UserRepository users,
                          NotificationRepository notifications, BlockRepository blocks,
                          FeedbackRepository feedback, RateLimiter rateLimiter, AwayAlerts awayAlerts,
                          Clock clock) {
        this.sessions = sessions;
        this.users = users;
        this.notifications = notifications;
        this.blocks = blocks;
        this.feedback = feedback;
        this.rateLimiter = rateLimiter;
        this.awayAlerts = awayAlerts;
        this.clock = clock;
    }

    /**
     * The current time, from the injected clock.
     *
     * @return now
     */
    private Instant now() {
        return Instant.now(clock);
    }

    /**
     * Loads the caller's account.
     *
     * @param username the caller's username
     * @return their account
     * @throws ApiException 401 if the account no longer exists
     */
    public User user(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    // ---------------------------------------------------------------- talker

    /**
     * Books a session. It waits until a companion accepts. When the talker asks for a companion by
     * name who is away, that companion gets a notification.
     *
     * @param username the caller's username
     * @param body     what to book
     * @return the new session, waiting
     * @throws ApiException 403 for companion accounts, 409 if the talker already has a session open,
     *                      400 if the requested companion isn't one they've talked with or either has
     *                      blocked the other, 429 after too many bookings in an hour
     */
    public SessionView start(String username, StartSessionRequest body) {
        User owner = user(username);
        if (owner.isListener()) {
            throw ApiException.forbidden("Companion accounts can't book sessions. Log in with an account for talking.");
        }
        if (sessions.hasOpenSession(owner)) {
            throw ApiException.conflict("You already have a session open");
        }
        rateLimiter.check("book:" + owner.getId(), BOOKINGS_PER_HOUR, Duration.ofHours(1));
        User requested = null;
        if (body.companionId() != null) {
            requested = users.findById(body.companionId()).filter(User::isListener).orElse(null);
            if (requested == null
                    || !sessions.existsByOwnerAndListenerAndStatus(owner, requested, SessionStatus.ENDED)) {
                throw ApiException.badRequest("You can only ask again for a companion you've talked with");
            }
            if (blocks.existsBetween(owner, requested)) {
                throw ApiException.badRequest("That companion isn't available. Choose anyone instead.");
            }
        }
        String name = body.displayName() == null ? "" : body.displayName().trim();
        Instant now = now();
        TalkSession session = sessions.save(TalkSession.builder()
                .owner(owner)
                .requestedListener(requested)
                .status(SessionStatus.WAITING)
                .language(body.language().trim())
                .minutes(body.minutes())
                .bookedMinutes(body.minutes())
                .displayName(name.isEmpty() ? null : name)
                .requestedAt(now)
                .ownerSeenAt(now)
                .amountCents(Pricing.sessionCents(body.minutes()))
                .build());
        // Asked for by name while away: leave them a notification for when they're back.
        if (requested != null && !online(requested)) {
            notifications.save(Notification.builder()
                    .recipient(requested)
                    .kind(Notification.ASKED_FOR_YOU)
                    .session(session)
                    .createdAt(now)
                    .build());
            awayAlerts.askedForYou(requested, session);
        }
        return view(session, owner);
    }

    /**
     * Every session the caller booked or listened to. Running sessions whose time is up are ended first.
     *
     * @param username the caller's username
     * @return the sessions, newest first, each from the caller's side
     */
    public List<SessionView> history(String username) {
        User me = user(username);
        return sessions.findHistory(me).stream()
                .peek(this::expireIfOver)
                .map(s -> view(s, me))
                .toList();
    }

    /**
     * One session, for either of its two people. The talker's reads also count as "still here",
     * which keeps their request alive.
     *
     * @param username the caller's username
     * @param id       the session
     * @return the session from the caller's side
     * @throws ApiException 404 if it doesn't exist or the caller isn't in it
     */
    public SessionView get(String username, Long id) {
        User me = user(username);
        TalkSession session = participant(id, me);
        if (isOwner(session, me)) {
            session.setOwnerSeenAt(now());
        }
        expireIfOver(session);
        return view(session, me);
    }

    /**
     * Stops waiting for one particular companion, so anyone who speaks the language may take it.
     *
     * @param username the caller's username
     * @param id       the session
     * @return the session, now open to anyone
     * @throws ApiException 404 if it isn't the caller's, 409 if a companion has already joined
     */
    public SessionView openToAnyone(String username, Long id) {
        User me = user(username);
        TalkSession session = owned(id, me);
        if (session.getStatus() != SessionStatus.WAITING) {
            throw ApiException.conflict("A companion has already joined");
        }
        session.setRequestedListener(null);
        session.setRequestDeclined(null);
        return view(session, me);
    }

    /**
     * The talker asks for more time. Nothing is added or charged until the companion says yes.
     *
     * @param username the caller's username
     * @param id       the session
     * @param minutes  how many minutes to ask for
     * @return the session, with the request pending
     * @throws ApiException 404 if it isn't the caller's, 409 if it isn't running or a request is
     *                      already pending, 400 if it would run past {@link #MAX_TOTAL_MINUTES}
     */
    public SessionView requestExtension(String username, Long id, int minutes) {
        User me = user(username);
        TalkSession session = owned(id, me);
        expireIfOver(session);
        if (session.getStatus() != SessionStatus.ACTIVE) {
            throw ApiException.conflict("This session isn't running");
        }
        if (session.getPendingExtension() != null) {
            throw ApiException.conflict("You're already waiting for an answer about more time");
        }
        if (session.getMinutes() + minutes > MAX_TOTAL_MINUTES) {
            throw ApiException.badRequest("Sessions can run up to " + MAX_TOTAL_MINUTES + " minutes");
        }
        session.setPendingExtension(minutes);
        return view(session, me);
    }

    /**
     * The talker takes back a request for more time.
     *
     * @param username the caller's username
     * @param id       the session
     * @return the session, with no request pending
     * @throws ApiException 404 if it isn't the caller's
     */
    public SessionView withdrawExtension(String username, Long id) {
        User me = user(username);
        TalkSession session = owned(id, me);
        session.setPendingExtension(null);
        return view(session, me);
    }

    /**
     * Ends the session for whoever asks. Before anyone joined it's simply cancelled, free. Once
     * running, the end time, the charge and the companion's earnings are worked out; see
     * {@link #finish}. Ending a session that's already over changes nothing.
     *
     * @param username the caller's username
     * @param id       the session
     * @return the session as it stands afterwards
     * @throws ApiException 404 if the caller isn't in it, or a companion tries to cancel a waiting request
     */
    public SessionView end(String username, Long id) {
        User me = user(username);
        TalkSession session = participant(id, me);
        if (session.getStatus() == SessionStatus.WAITING) {
            if (!isOwner(session, me)) {
                throw ApiException.notFound();
            }
            session.setStatus(SessionStatus.CANCELLED);
            session.setEndedAt(now());
            session.setEndedBy("talker");
            session.setRefunded(true);
        } else if (session.getStatus() == SessionStatus.ACTIVE) {
            Instant now = now();
            Instant end = session.scheduledEnd();
            finish(session, now.isBefore(end) ? now : end,
                    now.isBefore(end) ? (isOwner(session, me) ? "talker" : "companion") : "time");
        }
        return view(session, me);
    }

    // ---------------------------------------------------------------- companion

    /**
     * A companion goes available or away, and sets the languages they listen in.
     *
     * @param username the caller's username
     * @param body     available or not, and the languages
     * @return the saved availability
     * @throws ApiException 403 for non-companions, or for companions not yet approved going available;
     *                      400 if going available with no languages
     */
    public AvailabilityView setAvailability(String username, AvailabilityRequest body) {
        User me = listener(username);
        if (body.available() && !me.isApprovedCompanion()) {
            throw ApiException.forbidden("You can go available once your companion application is approved.");
        }
        TreeSet<String> languages = new TreeSet<>();
        if (body.languages() != null) {
            body.languages().forEach(l -> languages.add(l.trim()));
        }
        if (body.available() && languages.isEmpty()) {
            throw ApiException.badRequest("Pick at least one language you can listen in");
        }
        me.setLanguages(languages);
        me.setAvailable(body.available());
        me.setLastSeenAt(now());
        return new AvailabilityView(Boolean.TRUE.equals(me.getAvailable()), new TreeSet<>(me.getLanguages()));
    }

    /**
     * The Listen page's poll. It also records that the companion is still around, and cancels
     * requests whose talker has left. Available companions see open requests in their languages and
     * ones made for them by name; away companions see only the ones made for them by name.
     *
     * @param username the caller's username
     * @return availability, the session they're in (if any), and the requests they may take
     * @throws ApiException 403 for non-companions
     */
    public ListenerDashboard dashboard(String username) {
        User me = listener(username);
        Instant now = now();
        me.setLastSeenAt(now);

        Instant freshSince = now.minus(PRESENCE_TIMEOUT);
        sessions.findAbandoned(freshSince).forEach(s -> {
            s.setStatus(SessionStatus.CANCELLED);
            s.setEndedAt(now);
            s.setEndedBy("talker");
            s.setRefunded(true);
        });

        Long activeId = activeSessionOf(me);
        boolean available = Boolean.TRUE.equals(me.getAvailable()) && me.isApprovedCompanion();
        // Open requests only reach companions who are available; ones made for you by name
        // reach you even while you're away.
        List<TalkSession> waiting;
        if (activeId != null || !me.isApprovedCompanion()) {
            waiting = List.of();
        } else if (available && !me.getLanguages().isEmpty()) {
            waiting = sessions.findRequestsFor(me, me.getLanguages(), freshSince);
        } else {
            waiting = sessions.findDirectRequestsFor(me, freshSince);
        }
        List<RequestView> requests = waiting.stream()
                .map(s -> new RequestView(s.getId(), s.getLanguage(), s.getMinutes(), s.getDisplayName(),
                        s.getRequestedAt(), s.getRequestedListener() != null, Pricing.companionCents(s.getMinutes())))
                .toList();
        return new ListenerDashboard(available, new TreeSet<>(me.getLanguages()), activeId, requests);
    }

    /**
     * A companion takes a waiting request; the clock starts now. If two accept at once, only one gets it.
     *
     * @param username the caller's username
     * @param id       the session
     * @return the session, now active
     * @throws ApiException 403 for non-companions and companions not yet approved, 409 if they're
     *                      already in a session, the request isn't theirs to take, or someone else got it first
     */
    public SessionView accept(String username, Long id) {
        User me = listener(username);
        if (!me.isApprovedCompanion()) {
            throw ApiException.forbidden("You can take sessions once your companion application is approved.");
        }
        if (activeSessionOf(me) != null) {
            throw ApiException.conflict("Finish your current session first");
        }
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (!canTake(session, me)) {
            throw ApiException.conflict("This request isn't waiting any more");
        }
        if (sessions.claim(id, me, now()) == 0) {
            throw ApiException.conflict("Someone else is already with them");
        }
        TalkSession claimed = sessions.findById(id).orElseThrow(ApiException::notFound);
        claimed.setRequestDeclined(null);
        return view(claimed, me);
    }

    /**
     * A companion says no to a request made for them by name. Open requests can't be declined;
     * they're simply left for others.
     *
     * @param username the caller's username
     * @param id       the session
     * @throws ApiException 403 for non-companions, 404 if it isn't a waiting request made for them
     */
    public void decline(String username, Long id) {
        User me = listener(username);
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (session.getStatus() != SessionStatus.WAITING || !sameUser(session.getRequestedListener(), me)) {
            throw ApiException.notFound();
        }
        session.setRequestDeclined(true);
    }

    /**
     * The companion answers a request for more time. On a yes the minutes and the price go up. Either
     * way the answer is kept so the talker can be told.
     *
     * @param username the caller's username
     * @param id       the session
     * @param accept   true to add the time
     * @return the session afterwards
     * @throws ApiException 403 for non-companions, 404 if it isn't their session, 409 if there's no request
     */
    public SessionView decideExtension(String username, Long id, boolean accept) {
        User me = listener(username);
        TalkSession session = participant(id, me);
        if (!sameUser(session.getListener(), me)) {
            throw ApiException.notFound();
        }
        expireIfOver(session);
        Integer minutes = session.getPendingExtension();
        if (session.getStatus() != SessionStatus.ACTIVE || minutes == null) {
            throw ApiException.conflict("There's no request for more time");
        }
        if (accept) {
            session.setMinutes(session.getMinutes() + minutes);
            session.setAmountCents(session.getAmountCents() + Pricing.extensionCents(minutes));
        }
        session.setPendingExtension(null);
        session.setLastExtensionMinutes(minutes);
        session.setLastExtensionAccepted(accept);
        return view(session, me);
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Whether a companion may take a request: one made for them by name (even while away), or an open
     * one in a language they speak while available. Never when either has blocked the other.
     *
     * @param s  the session
     * @param me the companion
     * @return true if they may take it
     */
    private boolean canTake(TalkSession s, User me) {
        if (s.getStatus() != SessionStatus.WAITING || blocks.existsBetween(s.getOwner(), me)) {
            return false;
        }
        if (s.getRequestedListener() != null) {
            // Asked for by name: yours to answer, even if you were away.
            return sameUser(s.getRequestedListener(), me) && !s.isRequestDeclined();
        }
        return Boolean.TRUE.equals(me.getAvailable()) && me.getLanguages().contains(s.getLanguage());
    }

    /**
     * The session a companion is in right now, ending any whose time is up first.
     *
     * @param listener the companion
     * @return the active session's id, or null if they're free
     */
    private Long activeSessionOf(User listener) {
        List<TalkSession> active = sessions.findByListenerAndStatus(listener, SessionStatus.ACTIVE);
        active.forEach(this::expireIfOver);
        return active.stream().filter(s -> s.getStatus() == SessionStatus.ACTIVE)
                .map(TalkSession::getId).findFirst().orElse(null);
    }

    /**
     * Ends a running session whose time is up, whether or not anyone pressed End.
     *
     * @param session the session to check
     */
    private void expireIfOver(TalkSession session) {
        if (session.getStatus() == SessionStatus.ACTIVE) {
            Instant end = session.scheduledEnd();
            if (!now().isBefore(end)) {
                finish(session, end, "time");
            }
        }
    }

    /**
     * Ends a running session and settles it. Under 15% of the booked time it's free. If the companion
     * ended early, the talker pays only for the minutes talked. The companion is paid for their time.
     *
     * @param session the running session
     * @param endedAt when it ended (no later than its scheduled end)
     * @param endedBy "talker", "companion" or "time"
     */
    private void finish(TalkSession session, Instant endedAt, String endedBy) {
        // Read the start before setting a status: rows from before matching have no status and no
        // connectedAt, and getConnectedAt() falls back to the booking time only while status is null.
        // Store it so the start stays known once the row has a status.
        session.setConnectedAt(session.getConnectedAt());
        session.setStatus(SessionStatus.ENDED);
        session.setEndedAt(endedAt);
        session.setEndedBy(endedBy);
        session.setPendingExtension(null);
        Duration talked = Duration.between(session.getConnectedAt(), endedAt);
        boolean free = Pricing.isFree(talked, session.getBookedMinutes());
        // The companion cutting it short shouldn't cost the talker time they didn't get.
        boolean companionEndedEarly = "companion".equals(endedBy) && endedAt.isBefore(session.scheduledEnd());
        session.setRefunded(free);
        if (!free && companionEndedEarly) {
            session.setAmountCents(Math.min(session.getAmountCents(), Pricing.talkedCents(talked)));
        }
        // The companion is paid for their time: their share of the booked time, or just the minutes
        // they listened when it ended up free for the talker (Unmute covers that) or they ended it early.
        if (session.getListener() != null) {
            session.setCompanionEarningsCents(free || companionEndedEarly
                    ? Pricing.companionCentsForListened(talked)
                    : Pricing.companionCents(session.getMinutes()));
        }
    }

    /**
     * Loads the caller's account and checks it's a companion account.
     *
     * @param username the caller's username
     * @return their account
     * @throws ApiException 403 if it isn't a companion account
     */
    private User listener(String username) {
        User me = user(username);
        if (!me.isListener()) {
            throw ApiException.forbidden("Only companion accounts can do that");
        }
        return me;
    }

    /**
     * Loads a session the caller booked.
     *
     * @param id the session
     * @param me the caller
     * @return the session
     * @throws ApiException 404 if it doesn't exist or isn't theirs
     */
    private TalkSession owned(Long id, User me) {
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (!isOwner(session, me)) {
            throw ApiException.notFound();
        }
        return session;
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
     * Whether two accounts are the same, comparing ids (entities may be different proxies).
     *
     * @param a one account, may be null
     * @param b the other, may be null
     * @return true if both are present and have the same id
     */
    private static boolean sameUser(User a, User b) {
        return a != null && b != null && Objects.equals(a.getId(), b.getId());
    }

    /**
     * Whether a companion is online: available, and their Listen page checked in within
     * {@link #PRESENCE_TIMEOUT}.
     *
     * @param companion the companion
     * @return true if online
     */
    boolean online(User companion) {
        return Boolean.TRUE.equals(companion.getAvailable())
                && companion.getLastSeenAt() != null
                && companion.getLastSeenAt().isAfter(now().minus(PRESENCE_TIMEOUT));
    }

    /**
     * A companion as a talker sees them.
     *
     * @param user the companion, may be null
     * @return their id, first name and whether they're online; null if there's no companion
     */
    private CompanionView companion(User user) {
        return user == null ? null : new CompanionView(user.getId(), user.firstName(), online(user));
    }

    /**
     * A session as one of its two people sees it: talkers get companion details, companions get
     * their earnings, and neither gets more about the other than they should.
     *
     * @param s      the session
     * @param viewer the person looking
     * @return the view for that person
     */
    private SessionView view(TalkSession s, User viewer) {
        boolean talker = isOwner(s, viewer);
        Integer earnings = null;
        Integer pendingEarnings = null;
        if (!talker) {
            earnings = s.getCompanionEarningsCents() != null
                    ? s.getCompanionEarningsCents()
                    : Pricing.companionCents(s.getMinutes());
            if (s.getPendingExtension() != null) {
                pendingEarnings = Pricing.companionCents(s.getPendingExtension());
            }
        }
        ExtensionView last = s.getLastExtensionMinutes() == null ? null
                : new ExtensionView(s.getLastExtensionMinutes(), Boolean.TRUE.equals(s.getLastExtensionAccepted()));
        return new SessionView(
                s.getId(),
                s.getStatus().name().toLowerCase(),
                talker ? "talker" : "companion",
                s.getLanguage(),
                s.getMinutes(),
                s.getBookedMinutes(),
                s.getDisplayName(),
                s.getRequestedAt(),
                s.getConnectedAt(),
                s.getEndedAt(),
                s.getEndedBy(),
                s.getAmountCents(),
                s.isRefunded(),
                Pricing.freeSeconds(s.getBookedMinutes()),
                talker ? companion(s.getListener()) : null,
                talker ? companion(s.getRequestedListener()) : null,
                talker && s.isRequestDeclined(),
                s.getPendingExtension(),
                last,
                earnings,
                pendingEarnings,
                feedback.findBySessionAndAuthor(s, viewer).map(f -> f.getRating()).orElse(null),
                now());
    }
}
