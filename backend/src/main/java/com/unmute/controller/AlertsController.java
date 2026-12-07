package com.unmute.controller;

import com.unmute.model.User;
import com.unmute.push.PushService;
import com.unmute.push.VapidKeys;
import com.unmute.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Turning alerts on and off: push alerts per browser, and email alerts for companions. */
@RestController
@RequestMapping("/api")
public class AlertsController {

    /**
     * The keys a browser hands over when it subscribes.
     *
     * @param p256dh the browser's public key, base64url
     * @param auth   the browser's auth secret, base64url
     */
    public record Keys(@NotBlank @Size(max = 200) String p256dh, @NotBlank @Size(max = 100) String auth) {
    }

    /**
     * A browser's push subscription, as {@code PushSubscription.toJSON()} gives it.
     *
     * @param endpoint the push service address
     * @param keys     the browser's keys
     */
    public record SubscribeRequest(@NotBlank @Size(max = 1000) String endpoint, @NotNull @Valid Keys keys) {
    }

    /**
     * Removing a browser's subscription.
     *
     * @param endpoint the push service address
     */
    public record UnsubscribeRequest(@NotBlank @Size(max = 1000) String endpoint) {
    }

    /**
     * Turning email alerts on or off.
     *
     * @param emailAlerts true to be emailed when asked for while away
     */
    public record EmailAlertsRequest(@NotNull Boolean emailAlerts) {
    }

    /** Where accounts are stored. */
    private final UserRepository users;
    /** Keeps push subscriptions. */
    private final PushService push;
    /** The app's VAPID keys. */
    private final VapidKeys keys;

    /**
     * Creates the controller.
     *
     * @param users where accounts are stored
     * @param push  keeps push subscriptions
     * @param keys  the app's VAPID keys
     */
    public AlertsController(UserRepository users, PushService push, VapidKeys keys) {
        this.users = users;
        this.push = push;
        this.keys = keys;
    }

    /**
     * {@code GET /api/push/key}: the public key browsers need to subscribe.
     *
     * @return {@code {"publicKey": "..."}}
     */
    @GetMapping("/push/key")
    public Map<String, String> key() {
        return Map.of("publicKey", keys.publicKey());
    }

    /**
     * {@code POST /api/push/subscriptions}: turns on push alerts in this browser.
     *
     * @param body the browser's subscription
     * @param auth the logged-in caller
     * @return 204 No Content
     */
    @PostMapping("/push/subscriptions")
    public ResponseEntity<Void> subscribe(@Valid @RequestBody SubscribeRequest body, Authentication auth) {
        push.subscribe(user(auth), body.endpoint(), body.keys().p256dh(), body.keys().auth());
        return ResponseEntity.noContent().build();
    }

    /**
     * {@code POST /api/push/subscriptions/remove}: turns off push alerts in this browser.
     *
     * @param body the browser's push address
     * @param auth the logged-in caller
     * @return 204 No Content
     */
    @PostMapping("/push/subscriptions/remove")
    public ResponseEntity<Void> unsubscribe(@Valid @RequestBody UnsubscribeRequest body, Authentication auth) {
        push.unsubscribe(user(auth), body.endpoint());
        return ResponseEntity.noContent().build();
    }

    /**
     * {@code PUT /api/listener/email-alerts}: companions turn email alerts on or off.
     *
     * @param body on or off
     * @param auth the logged-in caller
     * @return {@code {"emailAlerts": true|false}}
     */
    @PutMapping("/listener/email-alerts")
    @Transactional
    public Map<String, Boolean> emailAlerts(@Valid @RequestBody EmailAlertsRequest body, Authentication auth) {
        User me = user(auth);
        me.setEmailAlerts(body.emailAlerts());
        return Map.of("emailAlerts", body.emailAlerts());
    }

    /**
     * Loads the caller's account.
     *
     * @param auth the logged-in caller
     * @return their account
     */
    private User user(Authentication auth) {
        return users.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }
}
