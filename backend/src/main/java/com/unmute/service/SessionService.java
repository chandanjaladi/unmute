package com.unmute.service;

import com.unmute.controller.ApiException;
import com.unmute.dto.SessionDtos.*;
import com.unmute.model.Notification;
import com.unmute.model.SessionStatus;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.repository.NotificationRepository;
import com.unmute.repository.TalkSessionRepository;
import com.unmute.repository.UserRepository;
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

    private final TalkSessionRepository sessions;
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final Clock clock;

    public SessionService(TalkSessionRepository sessions, UserRepository users,
                          NotificationRepository notifications, Clock clock) {
        this.sessions = sessions;
        this.users = users;
        this.notifications = notifications;
        this.clock = clock;
    }

    private Instant now() {
        return Instant.now(clock);
    }

    public User user(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    // ---------------------------------------------------------------- talker

    public SessionView start(String username, StartSessionRequest body) {
        User owner = user(username);
        if (owner.isListener()) {
            throw ApiException.forbidden("Companion accounts can't book sessions. Log in with an account for talking.");
        }
        if (sessions.hasOpenSession(owner)) {
            throw ApiException.conflict("You already have a session open");
        }
        User requested = null;
        if (body.companionId() != null) {
            requested = users.findById(body.companionId()).filter(User::isListener).orElse(null);
            if (requested == null
                    || !sessions.existsByOwnerAndListenerAndStatus(owner, requested, SessionStatus.ENDED)) {
                throw ApiException.badRequest("You can only ask again for a companion you've talked with");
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
        }
        return view(session, owner);
    }

    public List<SessionView> history(String username) {
        User me = user(username);
        return sessions.findHistory(me).stream()
                .peek(this::expireIfOver)
                .map(s -> view(s, me))
                .toList();
    }

    /** Either side reading the session; the talker's reads also count as "still here". */
    public SessionView get(String username, Long id) {
        User me = user(username);
        TalkSession session = participant(id, me);
        if (isOwner(session, me)) {
            session.setOwnerSeenAt(now());
        }
        expireIfOver(session);
        return view(session, me);
    }

    /** Stop waiting for one particular companion: anyone who speaks the language may take it. */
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

    public SessionView withdrawExtension(String username, Long id) {
        User me = user(username);
        TalkSession session = owned(id, me);
        session.setPendingExtension(null);
        return view(session, me);
    }

    /** Ends the session for whoever asks. Before anyone joined, it's simply cancelled. */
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

    public AvailabilityView setAvailability(String username, AvailabilityRequest body) {
        User me = listener(username);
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

    /** The Listen page's poll: also how the server knows the companion is still around. */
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
        boolean available = Boolean.TRUE.equals(me.getAvailable());
        // Open requests only reach companions who are available; ones made for you by name
        // reach you even while you're away.
        List<TalkSession> waiting;
        if (activeId != null) {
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

    public SessionView accept(String username, Long id) {
        User me = listener(username);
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

    /** Only a request made for you by name can be declined; open ones are simply left for others. */
    public void decline(String username, Long id) {
        User me = listener(username);
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (session.getStatus() != SessionStatus.WAITING || !sameUser(session.getRequestedListener(), me)) {
            throw ApiException.notFound();
        }
        session.setRequestDeclined(true);
    }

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

    private boolean canTake(TalkSession s, User me) {
        if (s.getStatus() != SessionStatus.WAITING) {
            return false;
        }
        if (s.getRequestedListener() != null) {
            // Asked for by name: yours to answer, even if you were away.
            return sameUser(s.getRequestedListener(), me) && !s.isRequestDeclined();
        }
        return Boolean.TRUE.equals(me.getAvailable()) && me.getLanguages().contains(s.getLanguage());
    }

    private Long activeSessionOf(User listener) {
        List<TalkSession> active = sessions.findByListenerAndStatus(listener, SessionStatus.ACTIVE);
        active.forEach(this::expireIfOver);
        return active.stream().filter(s -> s.getStatus() == SessionStatus.ACTIVE)
                .map(TalkSession::getId).findFirst().orElse(null);
    }

    /** A running session whose time is up is over, whether or not anyone pressed End. */
    private void expireIfOver(TalkSession session) {
        if (session.getStatus() == SessionStatus.ACTIVE) {
            Instant end = session.scheduledEnd();
            if (!now().isBefore(end)) {
                finish(session, end, "time");
            }
        }
    }

    private void finish(TalkSession session, Instant endedAt, String endedBy) {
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

    private User listener(String username) {
        User me = user(username);
        if (!me.isListener()) {
            throw ApiException.forbidden("Only companion accounts can do that");
        }
        return me;
    }

    private TalkSession owned(Long id, User me) {
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (!isOwner(session, me)) {
            throw ApiException.notFound();
        }
        return session;
    }

    private TalkSession participant(Long id, User me) {
        TalkSession session = sessions.findById(id).orElseThrow(ApiException::notFound);
        if (!isOwner(session, me) && !sameUser(session.getListener(), me)) {
            throw ApiException.notFound();
        }
        return session;
    }

    private static boolean isOwner(TalkSession session, User me) {
        return sameUser(session.getOwner(), me);
    }

    private static boolean sameUser(User a, User b) {
        return a != null && b != null && Objects.equals(a.getId(), b.getId());
    }

    boolean online(User companion) {
        return Boolean.TRUE.equals(companion.getAvailable())
                && companion.getLastSeenAt() != null
                && companion.getLastSeenAt().isAfter(now().minus(PRESENCE_TIMEOUT));
    }

    private CompanionView companion(User user) {
        return user == null ? null : new CompanionView(user.getId(), user.firstName(), online(user));
    }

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
                now());
    }
}
