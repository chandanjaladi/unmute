package com.unmute.controller;

import com.unmute.dto.SessionDtos.ExtendSessionRequest;
import com.unmute.dto.SessionDtos.ExtensionDecision;
import com.unmute.dto.SessionDtos.SessionView;
import com.unmute.dto.SessionDtos.StartSessionRequest;
import com.unmute.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Sessions, for both people in them. The talker books, asks for more time and can end;
 * the companion answers time requests and can end. See ListenerController for taking requests.
 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    /** The session rules. */
    private final SessionService service;

    /**
     * Creates the controller.
     *
     * @param service the session rules
     */
    public SessionController(SessionService service) {
        this.service = service;
    }

    /**
     * {@code GET /api/sessions}: sessions you booked or listened to.
     *
     * @param auth the logged-in caller
     * @return your sessions, newest first, each from your side
     */
    @GetMapping
    public List<SessionView> history(Authentication auth) {
        return service.history(auth.getName());
    }

    /**
     * {@code POST /api/sessions}: books a session. It waits until a companion accepts.
     *
     * @param body what to book
     * @param auth the logged-in caller
     * @return the new session, waiting (201 Created)
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionView start(@Valid @RequestBody StartSessionRequest body, Authentication auth) {
        return service.start(auth.getName(), body);
    }

    /**
     * {@code GET /api/sessions/{id}}: one session. Both screens poll this to follow it, and the
     * talker's polls also tell the server they're still there.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return the session from your side
     */
    @GetMapping("/{id}")
    public SessionView get(@PathVariable Long id, Authentication auth) {
        return service.get(auth.getName(), id);
    }

    /**
     * {@code POST /api/sessions/{id}/anyone}: stops waiting for one particular companion, so anyone
     * who speaks the language may take it.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return the session, now open to anyone
     */
    @PostMapping("/{id}/anyone")
    public SessionView openToAnyone(@PathVariable Long id, Authentication auth) {
        return service.openToAnyone(auth.getName(), id);
    }

    /**
     * {@code POST /api/sessions/{id}/extend}: the talker asks for more time. The companion must
     * accept before it's added or charged.
     *
     * @param id   the session
     * @param body how many minutes to ask for
     * @param auth the logged-in caller
     * @return the session, with the request pending
     */
    @PostMapping("/{id}/extend")
    public SessionView extend(@PathVariable Long id, @Valid @RequestBody ExtendSessionRequest body,
                              Authentication auth) {
        return service.requestExtension(auth.getName(), id, body.minutes());
    }

    /**
     * {@code POST /api/sessions/{id}/extend/withdraw}: the talker takes back a request for more time.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return the session, with no request pending
     */
    @PostMapping("/{id}/extend/withdraw")
    public SessionView withdrawExtension(@PathVariable Long id, Authentication auth) {
        return service.withdrawExtension(auth.getName(), id);
    }

    /**
     * {@code POST /api/sessions/{id}/extension}: the companion's answer to a request for more time.
     *
     * @param id   the session
     * @param body yes or no
     * @param auth the logged-in caller
     * @return the session, with the time added on a yes
     */
    @PostMapping("/{id}/extension")
    public SessionView decideExtension(@PathVariable Long id, @Valid @RequestBody ExtensionDecision body,
                                       Authentication auth) {
        return service.decideExtension(auth.getName(), id, body.accept());
    }

    /**
     * {@code POST /api/sessions/{id}/end}: either side ends the session. Ending while still waiting
     * cancels it at no charge. Ending twice is harmless.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return the finished session, with what it cost and earned
     */
    @PostMapping("/{id}/end")
    public SessionView end(@PathVariable Long id, Authentication auth) {
        return service.end(auth.getName(), id);
    }
}
