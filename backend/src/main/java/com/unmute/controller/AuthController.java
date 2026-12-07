package com.unmute.controller;

import com.unmute.dto.AuthDtos.ChangePasswordRequest;
import com.unmute.dto.AuthDtos.ErrorResponse;
import com.unmute.dto.AuthDtos.LoginRequest;
import com.unmute.dto.AuthDtos.SignupRequest;
import com.unmute.dto.AuthDtos.UpdateProfileRequest;
import com.unmute.dto.AuthDtos.UserResponse;
import com.unmute.model.User;
import com.unmute.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Sign-up, login and the current user. Logging out is {@code POST /api/auth/logout},
 * handled by Spring Security (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Where accounts are stored. */
    private final UserRepository userRepository;
    /** Hashes and checks passwords. */
    private final PasswordEncoder passwordEncoder;
    /** Checks a username and password at login. */
    private final AuthenticationManager authenticationManager;
    /** Keeps the logged-in user in the HTTP session. */
    private final SecurityContextRepository securityContextRepository;
    /** Holds the logged-in user for the current request. */
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    /**
     * Creates the controller.
     *
     * @param userRepository            where accounts are stored
     * @param passwordEncoder           hashes and checks passwords
     * @param authenticationManager     checks a username and password at login
     * @param securityContextRepository keeps the logged-in user in the HTTP session
     */
    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    /**
     * {@code GET /api/auth/csrf}: hands out a CSRF token. The XSRF-TOKEN cookie is set on this response too.
     *
     * @param token this request's CSRF token, supplied by Spring Security
     * @return {@code {"token": "..."}}
     */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    /**
     * {@code POST /api/auth/signup}: creates an account for someone who wants to talk.
     *
     * @param request the new account's details
     * @return 201 with the account, or 409 if the email or username is taken
     */
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request) {
        return register(request, User.ROLE_SPEAKER);
    }

    /**
     * {@code POST /api/auth/listener-signup}: creates a companion account.
     *
     * @param request the new account's details
     * @return 201 with the account, or 409 if the email or username is taken
     */
    @PostMapping("/listener-signup")
    public ResponseEntity<?> listenerSignup(@Valid @RequestBody SignupRequest request) {
        return register(request, User.ROLE_LISTENER);
    }

    /**
     * {@code POST /api/auth/login}: logs in with any kind of account.
     *
     * @param body     username and password
     * @param request  the HTTP request, whose session will hold the login
     * @param response the HTTP response, which gets the new session cookie
     * @return 200 with the account, or 401 if the username or password is wrong
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest body,
                                   HttpServletRequest request, HttpServletResponse response) {
        return logIn(body, null, request, response);
    }

    /**
     * {@code POST /api/auth/listener-login}: logs in, but only with a companion account.
     *
     * @param body     username and password
     * @param request  the HTTP request, whose session will hold the login
     * @param response the HTTP response, which gets the new session cookie
     * @return 200 with the account, 401 if the details are wrong, or 403 if it isn't a companion account
     */
    @PostMapping("/listener-login")
    public ResponseEntity<?> listenerLogin(@Valid @RequestBody LoginRequest body,
                                           HttpServletRequest request, HttpServletResponse response) {
        return logIn(body, User.ROLE_LISTENER, request, response);
    }

    /**
     * {@code GET /api/auth/me}: who is logged in. The front end asks this on every page load.
     *
     * @param authentication the logged-in caller
     * @return 200 with the account, or 401 if the account no longer exists
     */
    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName())
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(UserResponse.from(user)))
                .orElseGet(() -> error(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    /**
     * {@code PUT /api/auth/me}: changes your own name and email.
     *
     * @param body           the new name and email
     * @param authentication the logged-in caller
     * @return 200 with the updated account, or 409 if another account has that email
     */
    @PutMapping("/me")
    public ResponseEntity<?> updateMe(@Valid @RequestBody UpdateProfileRequest body,
                                            Authentication authentication) {
        User user = userRepository.findByUsername(authentication.getName()).orElse(null);
        if (user == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        String email = body.email().trim();
        if (userRepository.existsByEmailAndIdNot(email, user.getId())) {
            return error(HttpStatus.CONFLICT, "Email already in use");
        }
        user.setName(body.name().trim());
        user.setEmail(email);
        return ResponseEntity.ok(UserResponse.from(userRepository.save(user)));
    }

    /**
     * {@code PUT /api/auth/password}: changes your own password. The current one must be given again.
     *
     * @param body           the current and the new password
     * @param authentication the logged-in caller
     * @return 204 when changed, or 400 if the current password is wrong or the new one is the same
     */
    @PutMapping("/password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest body,
                                            Authentication authentication) {
        User user = userRepository.findByUsername(authentication.getName()).orElse(null);
        if (user == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        if (!passwordEncoder.matches(body.currentPassword(), user.getPassword())) {
            return error(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (passwordEncoder.matches(body.newPassword(), user.getPassword())) {
            return error(HttpStatus.BAD_REQUEST, "New password must be different from the current one");
        }
        user.setPassword(passwordEncoder.encode(body.newPassword()));
        userRepository.save(user);
        return ResponseEntity.noContent().build();
    }

    /**
     * Creates an account with a given role, after checking the email and username are free.
     *
     * @param request the new account's details
     * @param role    {@link User#ROLE_SPEAKER} or {@link User#ROLE_LISTENER}
     * @return 201 with the account, or 409 if the email or username is taken
     */
    private ResponseEntity<?> register(SignupRequest request, String role) {
        String email = request.email().trim();
        String username = request.username().trim();
        if (userRepository.existsByEmail(email)) {
            return error(HttpStatus.CONFLICT, "Email already in use");
        }
        if (userRepository.existsByUsername(username)) {
            return error(HttpStatus.CONFLICT, "Username already taken");
        }
        User user = User.builder()
                .name(request.name().trim())
                .email(email)
                .username(username)
                .password(passwordEncoder.encode(request.password()))
                .role(role)
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(userRepository.save(user)));
    }

    /**
     * Checks the username and password, starts a fresh HTTP session (so an id planted before login
     * is useless) and stores the login in it.
     *
     * @param body         username and password
     * @param requiredRole the role the account must have, or null for any
     * @param request      the HTTP request, whose session will hold the login
     * @param response     the HTTP response, which gets the new session cookie
     * @return 200 with the account, 401 if the details are wrong, or 403 if the role doesn't match
     */
    private ResponseEntity<?> logIn(LoginRequest body, String requiredRole,
                                    HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(body.username().trim(), body.password()));
        } catch (AuthenticationException e) {
            // Same message whether the username or the password is wrong.
            return error(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        User user = userRepository.findByUsername(authentication.getName()).orElseThrow();
        if (requiredRole != null && !requiredRole.equals(user.getRole())) {
            return error(HttpStatus.FORBIDDEN, "This isn't a companion account. Choose \"I want to talk\" to log in.");
        }

        // New session id on login, so a session id planted before login is useless.
        request.getSession(true);
        request.changeSessionId();

        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return ResponseEntity.ok(UserResponse.from(user));
    }

    /**
     * An error response in the API's usual shape.
     *
     * @param status  the HTTP status
     * @param message what went wrong
     * @return the response, with body {@code {"message": ...}}
     */
    private static ResponseEntity<?> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(message));
    }
}
