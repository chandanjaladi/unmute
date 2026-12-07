package com.unmute.controller;

import com.unmute.dto.SafetyDtos.BlockView;
import com.unmute.dto.SafetyDtos.FeedbackRequest;
import com.unmute.dto.SafetyDtos.ReportRequest;
import com.unmute.service.SafetyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Reporting and blocking the other person in a session, your blocks, and feedback on a session. */
@RestController
@RequestMapping("/api")
public class SafetyController {

    /** The safety rules. */
    private final SafetyService service;

    /**
     * Creates the controller.
     *
     * @param service the safety rules
     */
    public SafetyController(SafetyService service) {
        this.service = service;
    }

    /**
     * {@code POST /api/sessions/{id}/report}: reports the other person in a session for an admin to review.
     *
     * @param id   the session
     * @param body the reason, details and whether to block them too
     * @param auth the logged-in caller
     * @return 201 Created
     */
    @PostMapping("/sessions/{id}/report")
    public ResponseEntity<Void> report(@PathVariable Long id, @Valid @RequestBody ReportRequest body,
                                       Authentication auth) {
        service.report(auth.getName(), id, body);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /**
     * {@code POST /api/sessions/{id}/block}: blocks the other person in a session; you're never matched again.
     *
     * @param id   the session
     * @param auth the logged-in caller
     * @return the block
     */
    @PostMapping("/sessions/{id}/block")
    public BlockView block(@PathVariable Long id, Authentication auth) {
        return service.block(auth.getName(), id);
    }

    /**
     * {@code POST /api/sessions/{id}/feedback}: how the session felt, once it has ended.
     *
     * @param id   the session
     * @param body the rating and an optional comment
     * @param auth the logged-in caller
     * @return 204 No Content
     */
    @PostMapping("/sessions/{id}/feedback")
    public ResponseEntity<Void> feedback(@PathVariable Long id, @Valid @RequestBody FeedbackRequest body,
                                         Authentication auth) {
        service.giveFeedback(auth.getName(), id, body);
        return ResponseEntity.noContent().build();
    }

    /**
     * {@code GET /api/blocks}: everyone you've blocked.
     *
     * @param auth the logged-in caller
     * @return your blocks, newest first
     */
    @GetMapping("/blocks")
    public List<BlockView> blocks(Authentication auth) {
        return service.blocks(auth.getName());
    }

    /**
     * {@code POST /api/blocks/{id}/remove}: unblocks someone.
     *
     * @param id   the block
     * @param auth the logged-in caller
     * @return 204 No Content
     */
    @PostMapping("/blocks/{id}/remove")
    public ResponseEntity<Void> unblock(@PathVariable Long id, Authentication auth) {
        service.unblock(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
