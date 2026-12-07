package com.unmute.controller;

import com.unmute.dto.AuthDtos.ForgotPasswordRequest;
import com.unmute.dto.AuthDtos.ResetPasswordRequest;
import com.unmute.mail.Mailer;
import com.unmute.model.PasswordResetToken;
import com.unmute.model.User;
import com.unmute.repository.PasswordResetTokenRepository;
import com.unmute.repository.UserRepository;
import com.unmute.safety.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * "Forgot password?": emails a link that sets a new password. The answer to asking for a link is the
 * same whether or not the email belongs to an account, so nobody can use it to find out who has one.
 */
@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {

    /** How long a reset link works. */
    static final Duration LINK_LIFETIME = Duration.ofHours(1);
    /** Reset requests allowed per address per hour. */
    static final int REQUESTS_PER_HOUR = 5;

    /** Where accounts are stored. */
    private final UserRepository users;
    /** Where reset links are stored. */
    private final PasswordResetTokenRepository tokens;
    /** Hashes the new password. */
    private final PasswordEncoder passwordEncoder;
    /** Sends the email. */
    private final Mailer mailer;
    /** Limits how often links can be asked for. */
    private final RateLimiter rateLimiter;
    /** The clock "now" is read from. */
    private final Clock clock;
    /** Where people open the app, for the link in the email. */
    private final String publicUrl;
    /** Makes the tokens. */
    private final SecureRandom random = new SecureRandom();

    /**
     * Creates the controller.
     *
     * @param users           where accounts are stored
     * @param tokens          where reset links are stored
     * @param passwordEncoder hashes the new password
     * @param mailer          sends the email
     * @param rateLimiter     limits how often links can be asked for
     * @param clock           the clock "now" is read from
     * @param publicUrl       where people open the app, from {@code unmute.public-url}
     */
    public PasswordResetController(UserRepository users, PasswordResetTokenRepository tokens,
                                   PasswordEncoder passwordEncoder, Mailer mailer, RateLimiter rateLimiter,
                                   Clock clock, @Value("${unmute.public-url:http://localhost:3000}") String publicUrl) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    /**
     * {@code POST /api/auth/forgot-password}: emails a reset link if the address belongs to an account.
     * Any earlier links for that account stop working.
     *
     * @param body    the email address
     * @param request the HTTP request, for the caller's address (requests are limited per address)
     * @return 204 whether or not there's an account, or 429 after too many requests
     */
    @PostMapping("/forgot-password")
    @Transactional
    public ResponseEntity<Void> forgot(@Valid @RequestBody ForgotPasswordRequest body, HttpServletRequest request) {
        rateLimiter.check("forgot:" + request.getRemoteAddr(), REQUESTS_PER_HOUR, Duration.ofHours(1));
        users.findByEmailIgnoreCase(body.email().trim())
                .filter(user -> !user.isGuest() && !user.isSuspended())
                .ifPresent(this::sendLink);
        return ResponseEntity.noContent().build();
    }

    /**
     * {@code POST /api/auth/reset-password}: sets a new password with a link's token. The link, and any
     * other unused ones for the account, stop working.
     *
     * @param body the token and the new password
     * @return 204 when changed, or 400 if the link is wrong, used or expired
     */
    @PostMapping("/reset-password")
    @Transactional
    public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest body) {
        Instant now = Instant.now(clock);
        PasswordResetToken token = tokens.findByTokenHash(hash(body.token().trim()))
                .filter(t -> t.getUsedAt() == null && now.isBefore(t.getExpiresAt()))
                .orElseThrow(() -> ApiException.badRequest(
                        "This reset link doesn't work any more. Ask for a new one."));
        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(body.newPassword()));
        tokens.useUpAll(user, now);
        return ResponseEntity.noContent().build();
    }

    /**
     * Makes a new link for an account, stores its hash, and emails it.
     *
     * @param user the account
     */
    private void sendLink(User user) {
        Instant now = Instant.now(clock);
        tokens.useUpAll(user, now);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(PasswordResetToken.builder()
                .user(user)
                .tokenHash(hash(token))
                .expiresAt(now.plus(LINK_LIFETIME))
                .build());
        String link = publicUrl + "/reset-password?token=" + token;
        mailer.send(user.getEmail(), "Reset your Unmute password", """
                Hi %s,

                Someone asked to reset the password for your Unmute account (%s).
                To choose a new password, open this link within the next hour:

                %s

                If it wasn't you, you can ignore this email. Your password stays the same.

                Unmute
                """.formatted(firstName(user), user.getUsername(), link));
    }

    /**
     * The name to greet someone by in an email.
     *
     * @param user the account
     * @return their first name, or "there" if they have none
     */
    private static String firstName(User user) {
        String name = user.getName() == null ? "" : user.getName().trim();
        return name.isEmpty() ? "there" : name.split("\\s+")[0];
    }

    /**
     * SHA-256 of a token, hex-encoded, which is what's stored.
     *
     * @param token the token from the link
     * @return the hash
     */
    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).toLowerCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
