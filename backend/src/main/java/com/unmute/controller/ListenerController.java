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

    private final SessionService service;

    public ListenerController(SessionService service) {
        this.service = service;
    }

    /** Polled by the Listen page: availability, any session in progress, and waiting requests. */
    @GetMapping("/dashboard")
    public ListenerDashboard dashboard(Authentication auth) {
        return service.dashboard(auth.getName());
    }

    @PutMapping("/availability")
    public AvailabilityView availability(@Valid @RequestBody AvailabilityRequest body, Authentication auth) {
        return service.setAvailability(auth.getName(), body);
    }

    @PostMapping("/requests/{id}/accept")
    public SessionView accept(@PathVariable Long id, Authentication auth) {
        return service.accept(auth.getName(), id);
    }

    @PostMapping("/requests/{id}/decline")
    public ResponseEntity<Void> decline(@PathVariable Long id, Authentication auth) {
        service.decline(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
