package com.unmute.controller;

import com.unmute.dto.AuthDtos.ErrorResponse;
import com.unmute.dto.SessionDtos.ExtendSessionRequest;
import com.unmute.dto.SessionDtos.SessionResponse;
import com.unmute.dto.SessionDtos.StartSessionRequest;
import com.unmute.model.TalkSession;
import com.unmute.model.User;
import com.unmute.repository.TalkSessionRepository;
import com.unmute.repository.UserRepository;
import com.unmute.service.Pricing;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** The logged-in user's sessions: start, add time, end, and the history list. */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    /** No session runs longer than this, extensions included. */
    static final int MAX_TOTAL_MINUTES = 120;

    private final TalkSessionRepository sessions;
    private final UserRepository users;
    private final Clock clock;

    public SessionController(TalkSessionRepository sessions, UserRepository users, Clock clock) {
        this.sessions = sessions;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<SessionResponse> history(Authentication auth) {
        return sessions.findByOwnerUsernameOrderByStartedAtDesc(auth.getName()).stream()
                .map(SessionResponse::from)
                .toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> start(@Valid @RequestBody StartSessionRequest body, Authentication auth) {
        User owner = users.findByUsername(auth.getName()).orElse(null);
        if (owner == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        String name = body.displayName() == null ? "" : body.displayName().trim();
        TalkSession session = sessions.save(TalkSession.builder()
                .owner(owner)
                .language(body.language().trim())
                .minutes(body.minutes())
                .displayName(name.isEmpty() ? null : name)
                .startedAt(Instant.now(clock))
                .amountCents(Pricing.sessionCents(body.minutes()))
                .build());
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionResponse.from(session));
    }

    @PostMapping("/{id}/extend")
    @Transactional
    public ResponseEntity<?> extend(@PathVariable Long id, @Valid @RequestBody ExtendSessionRequest body,
                                    Authentication auth) {
        TalkSession session = sessions.findByIdAndOwnerUsername(id, auth.getName()).orElse(null);
        if (session == null) {
            return error(HttpStatus.NOT_FOUND, "Session not found");
        }
        if (!session.isActive()) {
            return error(HttpStatus.CONFLICT, "This session has already ended");
        }
        if (session.getMinutes() + body.minutes() > MAX_TOTAL_MINUTES) {
            return error(HttpStatus.BAD_REQUEST, "Sessions can run up to " + MAX_TOTAL_MINUTES + " minutes");
        }
        session.setMinutes(session.getMinutes() + body.minutes());
        session.setAmountCents(session.getAmountCents() + Pricing.extensionCents(body.minutes()));
        return ResponseEntity.ok(SessionResponse.from(session));
    }

    /** Ends the session. Inside the free window nothing is charged. Ending twice is harmless. */
    @PostMapping("/{id}/end")
    @Transactional
    public ResponseEntity<?> end(@PathVariable Long id, Authentication auth) {
        TalkSession session = sessions.findByIdAndOwnerUsername(id, auth.getName()).orElse(null);
        if (session == null) {
            return error(HttpStatus.NOT_FOUND, "Session not found");
        }
        if (session.isActive()) {
            Instant now = Instant.now(clock);
            // A session also ends on its own once its time is up.
            Instant scheduledEnd = session.getStartedAt().plus(Duration.ofMinutes(session.getMinutes()));
            session.setEndedAt(now.isBefore(scheduledEnd) ? now : scheduledEnd);
            session.setRefunded(Duration.between(session.getStartedAt(), session.getEndedAt())
                    .compareTo(Pricing.FREE_WINDOW) < 0);
        }
        return ResponseEntity.ok(SessionResponse.from(session));
    }

    private static ResponseEntity<?> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(message));
    }
}
