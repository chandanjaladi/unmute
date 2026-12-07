package com.unmute.controller;

import com.unmute.dto.SessionDtos.AvailabilityRequest;
import com.unmute.dto.SessionDtos.AvailabilityView;
import com.unmute.dto.SessionDtos.ListenerDashboard;
import com.unmute.dto.SessionDtos.SessionView;
import com.unmute.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** The companion's side: being available, seeing who's waiting, and taking a request. */
@RestController
@RequestMapping("/api/listener")
public class ListenerController {

    /** The session rules. */
    private final SessionService service;

    /**
     * Creates the controller.
     *
     * @param service the session rules
     */
    public ListenerController(SessionService service) {
        this.service = service;
    }

    /**
     * {@code GET /api/listener/dashboard}: polled by the Listen page. Each call also tells the server
     * the companion is still around.
     *
     * @param auth the logged-in caller
     * @return availability, any session in progress, and the requests they may take
     */
    @GetMapping("/dashboard")
    public ListenerDashboard dashboard(Authentication auth) {
        return service.dashboard(auth.getName());
    }

    /**
     * {@code PUT /api/listener/availability}: goes available or away, and sets languages.
     *
     * @param body available or not, and the languages
     * @param auth the logged-in caller
     * @return the saved availability
     */
    @PutMapping("/availability")
    public AvailabilityView availability(@Valid @RequestBody AvailabilityRequest body, Authentication auth) {
        return service.setAvailability(auth.getName(), body);
    }

    /**
     * {@code POST /api/listener/requests/{id}/accept}: takes a waiting request. The clock starts now.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return the session, now active
     */
    @PostMapping("/requests/{id}/accept")
    public SessionView accept(@PathVariable Long id, Authentication auth) {
        return service.accept(auth.getName(), id);
    }

    /**
     * {@code POST /api/listener/requests/{id}/decline}: says no to a request made for you by name.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return 204 No Content
     */
    @PostMapping("/requests/{id}/decline")
    public ResponseEntity<Void> decline(@PathVariable Long id, Authentication auth) {
        service.decline(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
