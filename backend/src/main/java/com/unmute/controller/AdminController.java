package com.unmute.controller;

import com.unmute.dto.SafetyDtos.AdminReportView;
import com.unmute.dto.SafetyDtos.CompanionApplicationView;
import com.unmute.dto.SafetyDtos.CompanionDecision;
import com.unmute.dto.SafetyDtos.ReviewRequest;
import com.unmute.service.SafetyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** The admin's review pages: reports, and companion applications. Admins only (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    /** The safety rules. */
    private final SafetyService service;

    /**
     * Creates the controller.
     *
     * @param service the safety rules
     */
    public AdminController(SafetyService service) {
        this.service = service;
    }

    /**
     * {@code GET /api/admin/reports?status=open}: reports in one status.
     *
     * @param status "open" (the default), "dismissed" or "actioned"
     * @return the reports, oldest first
     */
    @GetMapping("/reports")
    public List<AdminReportView> reports(@RequestParam(defaultValue = "open") String status) {
        return service.reports(status);
    }

    /**
     * {@code POST /api/admin/reports/{id}/review}: dismisses a report or suspends the reported account.
     *
     * @param id   the report
     * @param body the action and a note
     * @param auth the logged-in admin
     * @return the reviewed report
     */
    @PostMapping("/reports/{id}/review")
    public AdminReportView review(@PathVariable Long id, @Valid @RequestBody ReviewRequest body,
                                  Authentication auth) {
        return service.review(auth.getName(), id, body);
    }

    /**
     * {@code GET /api/admin/companions?status=pending}: companion applications in one status.
     *
     * @param status "pending" (the default), "approved" or "declined"
     * @return the applications
     */
    @GetMapping("/companions")
    public List<CompanionApplicationView> companions(@RequestParam(defaultValue = "pending") String status) {
        return service.companions(status);
    }

    /**
     * {@code POST /api/admin/companions/{id}}: approves or declines a companion. They're emailed the outcome.
     *
     * @param id   the companion's account id
     * @param body approve or decline
     * @return 204 No Content
     */
    @PostMapping("/companions/{id}")
    public ResponseEntity<Void> decide(@PathVariable Long id, @Valid @RequestBody CompanionDecision body) {
        service.decideCompanion(id, body.approve());
        return ResponseEntity.noContent().build();
    }
}
