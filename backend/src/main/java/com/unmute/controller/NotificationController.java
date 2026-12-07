package com.unmute.controller;

import com.unmute.dto.FinanceDtos.NotificationView;
import com.unmute.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Your notifications, newest first, and marking them read. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    /** The notification rules. */
    private final NotificationService service;

    /**
     * Creates the controller.
     *
     * @param service the notification rules
     */
    public NotificationController(NotificationService service) {
        this.service = service;
    }

    /**
     * {@code GET /api/notifications}: your recent notifications.
     *
     * @param auth the logged-in caller
     * @return up to 20, newest first
     */
    @GetMapping
    public List<NotificationView> list(Authentication auth) {
        return service.list(auth.getName());
    }

    /**
     * {@code POST /api/notifications/read}: marks all your notifications read.
     *
     * @param auth the logged-in caller
     * @return 204 No Content
     */
    @PostMapping("/read")
    public ResponseEntity<Void> markAllRead(Authentication auth) {
        service.markAllRead(auth.getName());
        return ResponseEntity.noContent().build();
    }
}
