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

    private final SessionService service;

    public SessionController(SessionService service) {
        this.service = service;
    }

    /** Sessions you booked or listened to, newest first. */
    @GetMapping
    public List<SessionView> history(Authentication auth) {
        return service.history(auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionView start(@Valid @RequestBody StartSessionRequest body, Authentication auth) {
        return service.start(auth.getName(), body);
    }

    /** Both screens poll this to follow the session. */
    @GetMapping("/{id}")
    public SessionView get(@PathVariable Long id, Authentication auth) {
        return service.get(auth.getName(), id);
    }

    /** Stop waiting for a particular companion; anyone may take it. */
    @PostMapping("/{id}/anyone")
    public SessionView openToAnyone(@PathVariable Long id, Authentication auth) {
        return service.openToAnyone(auth.getName(), id);
    }

    /** The talker asks for more time; the companion must accept before it's added or charged. */
    @PostMapping("/{id}/extend")
    public SessionView extend(@PathVariable Long id, @Valid @RequestBody ExtendSessionRequest body,
                              Authentication auth) {
        return service.requestExtension(auth.getName(), id, body.minutes());
    }

    @PostMapping("/{id}/extend/withdraw")
    public SessionView withdrawExtension(@PathVariable Long id, Authentication auth) {
        return service.withdrawExtension(auth.getName(), id);
    }

    /** The companion's answer to a request for more time. */
    @PostMapping("/{id}/extension")
    public SessionView decideExtension(@PathVariable Long id, @Valid @RequestBody ExtensionDecision body,
                                       Authentication auth) {
        return service.decideExtension(auth.getName(), id, body.accept());
    }

    /** Either side ends it. Ending while still waiting cancels it at no charge. */
    @PostMapping("/{id}/end")
    public SessionView end(@PathVariable Long id, Authentication auth) {
        return service.end(auth.getName(), id);
    }
}
