package com.unmute.controller;

import com.unmute.dto.AuthDtos.ChangePasswordRequest;
import com.unmute.dto.AuthDtos.ErrorResponse;
import com.unmute.dto.AuthDtos.GuestRequest;
import com.unmute.dto.AuthDtos.LoginRequest;
import com.unmute.dto.AuthDtos.SignupRequest;
import com.unmute.dto.AuthDtos.UpdateProfileRequest;
import com.unmute.dto.AuthDtos.UserResponse;
import com.unmute.model.CompanionStatus;
import com.unmute.model.User;
import com.unmute.repository.UserRepository;
import com.unmute.safety.RateLimiter;
import com.unmute.security.Admins;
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
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

/**
 * Sign-up, login, guests and the current user. Logging out is {@code POST /api/auth/logout},
 * handled by Spring Security (see SecurityConfig). Password resets are in {@link PasswordResetController}.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Login attempts allowed per address and username within {@link #LOGIN_WINDOW}. */
    static final int LOGIN_ATTEMPTS = 10;
    /** The window login attempts are counted over. */
    static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    /** New accounts (including guests) allowed per address per hour. */
    static final int SIGNUPS_PER_HOUR = 10;

    /** Where accounts are stored. */
    private final UserRepository userRepository;
    /** Hashes and checks passwords. */
    private final PasswordEncoder passwordEncoder;
    /** Checks a username and password at login. */
    private final AuthenticationManager authenticationManager;
    /** Loads an account with its roles, to log in a new guest. */
    private final UserDetailsService userDetailsService;
    /** Keeps the logged-in user in the HTTP session. */
    private final SecurityContextRepository securityContextRepository;
    /** Who the admins are. */
    private final Admins admins;
    /** Limits login and sign-up attempts. */
    private final RateLimiter rateLimiter;
    /** The clock "now" is read from. */
    private final Clock clock;
    /** Holds the logged-in user for the current request. */
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();
    /** Makes guest usernames and passwords. */
    private final SecureRandom random = new SecureRandom();

    /**
     * Creates the controller.
     *
     * @param userRepository            where accounts are stored
     * @param passwordEncoder           hashes and checks passwords
     * @param authenticationManager     checks a username and password at login
     * @param userDetailsService        loads an account with its roles
     * @param securityContextRepository keeps the logged-in user in the HTTP session
     * @param admins                    who the admins are
     * @param rateLimiter               limits login and sign-up attempts
     * @param clock                     the clock "now" is read from
     */
    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager,
                          UserDetailsService userDetailsService,
                          SecurityContextRepository securityContextRepository,
                          Admins admins,
                          RateLimiter rateLimiter,
                          Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.securityContextRepository = securityContextRepository;
        this.admins = admins;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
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
     * @param body    the new account's details, including agreeing to the terms
     * @param request the HTTP request, for the caller's address (sign-ups are limited per address)
     * @return 201 with the account, 409 if the email or username is taken, or 429 after too many sign-ups
     */
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest body, HttpServletRequest request) {
        rateLimiter.check("signup:" + request.getRemoteAddr(), SIGNUPS_PER_HOUR, Duration.ofHours(1));
        return register(body, User.ROLE_SPEAKER);
    }

    /**
     * {@code POST /api/auth/listener-signup}: creates a companion account. It starts pending: the
     * companion takes the pledge, then an admin reviews them before they can take sessions.
     *
     * @param body    the new account's details, including agreeing to the terms
     * @param request the HTTP request, for the caller's address
     * @return 201 with the account, 409 if the email or username is taken, or 429 after too many sign-ups
     */
    @PostMapping("/listener-signup")
    public ResponseEntity<?> listenerSignup(@Valid @RequestBody SignupRequest body, HttpServletRequest request) {
        rateLimiter.check("signup:" + request.getRemoteAddr(), SIGNUPS_PER_HOUR, Duration.ofHours(1));
        return register(body, User.ROLE_LISTENER);
    }

    /**
     * {@code POST /api/auth/guest}: continues without an account. Makes a guest account behind the
     * scenes and logs it in, so booking works as usual. Guests have no email or password, so they can't
     * log back in once they log out.
     *
     * @param body     agreement to the terms
     * @param request  the HTTP request, whose session will hold the login
     * @param response the HTTP response, which gets the new session cookie
     * @return 201 with the guest account, or 429 after too many from one address
     */
    @PostMapping("/guest")
    public ResponseEntity<?> guest(@Valid @RequestBody GuestRequest body,
                                   HttpServletRequest request, HttpServletResponse response) {
        rateLimiter.check("signup:" + request.getRemoteAddr(), SIGNUPS_PER_HOUR, Duration.ofHours(1));
        String username;
        do {
            username = "guest-" + HexFormat.of().formatHex(randomBytes(4));
        } while (userRepository.existsByUsername(username));
        User guest = userRepository.save(User.builder()
                .name("Guest")
                .username(username)
                // Nobody knows this password: guests can't log in with one.
                .password(passwordEncoder.encode(HexFormat.of().formatHex(randomBytes(24))))
                .role(User.ROLE_SPEAKER)
                .guest(true)
                .termsAcceptedAt(Instant.now(clock))
                .build());
        var details = userDetailsService.loadUserByUsername(guest.getUsername());
        startLoggedInSession(UsernamePasswordAuthenticationToken.authenticated(
                details.getUsername(), null, details.getAuthorities()), request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(guest));
    }

    /**
     * {@code POST /api/auth/login}: logs in with any kind of account.
     *
     * @param body     username and password
     * @param request  the HTTP request, whose session will hold the login
     * @param response the HTTP response, which gets the new session cookie
     * @return 200 with the account, 401 if the details are wrong, 403 if suspended, or 429 after too many tries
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
     * @return 200 with the account, 401 if the details are wrong, 403 if it isn't a companion account or is
     *         suspended, or 429 after too many tries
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
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(response(user)))
                .orElseGet(() -> error(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    /**
     * {@code PUT /api/auth/me}: changes your own name and email.
     *
     * @param body           the new name and email
     * @param authentication the logged-in caller
     * @return 200 with the updated account, 403 for guests, or 409 if another account has that email
     */
    @PutMapping("/me")
    public ResponseEntity<?> updateMe(@Valid @RequestBody UpdateProfileRequest body,
                                      Authentication authentication) {
        User user = userRepository.findByUsername(authentication.getName()).orElse(null);
        if (user == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        if (user.isGuest()) {
            return error(HttpStatus.FORBIDDEN, "Guests don't have a profile. Create an account to keep one.");
        }
        String email = body.email().trim();
        if (userRepository.existsByEmailAndIdNot(email, user.getId())) {
            return error(HttpStatus.CONFLICT, "Email already in use");
        }
        user.setName(body.name().trim());
        user.setEmail(email);
        return ResponseEntity.ok(response(userRepository.save(user)));
    }

    /**
     * {@code PUT /api/auth/password}: changes your own password. The current one must be given again.
     *
     * @param body           the current and the new password
     * @param authentication the logged-in caller
     * @return 204 when changed, 403 for guests, or 400 if the current password is wrong or the new one is the same
     */
    @PutMapping("/password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest body,
                                            Authentication authentication) {
        User user = userRepository.findByUsername(authentication.getName()).orElse(null);
        if (user == null) {
            return error(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        if (user.isGuest()) {
            return error(HttpStatus.FORBIDDEN, "Guests don't have a password.");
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
     * Creates an account with a given role, after checking the email and username are free. Records
     * when the terms were agreed to. Companions start pending.
     *
     * @param body the new account's details
     * @param role {@link User#ROLE_SPEAKER} or {@link User#ROLE_LISTENER}
     * @return 201 with the account, or 409 if the email or username is taken
     */
    private ResponseEntity<?> register(SignupRequest body, String role) {
        String email = body.email().trim();
        String username = body.username().trim();
        if (userRepository.existsByEmail(email)) {
            return error(HttpStatus.CONFLICT, "Email already in use");
        }
        if (userRepository.existsByUsername(username)) {
            return error(HttpStatus.CONFLICT, "Username already taken");
        }
        User user = User.builder()
                .name(body.name().trim())
                .email(email)
                .username(username)
                .password(passwordEncoder.encode(body.password()))
                .role(role)
                .termsAcceptedAt(Instant.now(clock))
                .companionStatus(User.ROLE_LISTENER.equals(role) ? CompanionStatus.PENDING : null)
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(response(userRepository.save(user)));
    }

    /**
     * Checks the username and password, refuses suspended accounts, and starts a logged-in session.
     * Attempts are limited per address and username; a successful login clears the count.
     *
     * @param body         username and password
     * @param requiredRole the role the account must have, or null for any
     * @param request      the HTTP request, whose session will hold the login
     * @param response     the HTTP response, which gets the new session cookie
     * @return 200 with the account, 401 if the details are wrong, 403 if the role doesn't match or the
     *         account is suspended
     */
    private ResponseEntity<?> logIn(LoginRequest body, String requiredRole,
                                    HttpServletRequest request, HttpServletResponse response) {
        String username = body.username().trim();
        String limitKey = "login:" + request.getRemoteAddr() + ":" + username.toLowerCase(Locale.ROOT);
        rateLimiter.check(limitKey, LOGIN_ATTEMPTS, LOGIN_WINDOW);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, body.password()));
        } catch (AuthenticationException e) {
            // Same message whether the username or the password is wrong.
            return error(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        rateLimiter.reset(limitKey);

        User user = userRepository.findByUsername(authentication.getName()).orElseThrow();
        if (user.isSuspended()) {
            return error(HttpStatus.FORBIDDEN,
                    "This account is suspended after a report. If you think this is a mistake, please contact us.");
        }
        if (requiredRole != null && !requiredRole.equals(user.getRole())) {
            return error(HttpStatus.FORBIDDEN, "This isn't a companion account. Choose \"I want to talk\" to log in.");
        }
        startLoggedInSession(authentication, request, response);
        return ResponseEntity.ok(response(user));
    }

    /**
     * Starts a fresh HTTP session (so a session id planted before login is useless) and stores the
     * login in it.
     *
     * @param authentication the logged-in account and its roles
     * @param request        the HTTP request
     * @param response       the HTTP response, which gets the new session cookie
     */
    private void startLoggedInSession(Authentication authentication,
                                      HttpServletRequest request, HttpServletResponse response) {
        request.getSession(true);
        request.changeSessionId();
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    /**
     * The API's view of an account, with whether it's an admin.
     *
     * @param user the account
     * @return its public details
     */
    private UserResponse response(User user) {
        return UserResponse.from(user, admins.isAdmin(user.getUsername()));
    }

    /**
     * Random bytes from a cryptographically strong source.
     *
     * @param count how many
     * @return the bytes
     */
    private byte[] randomBytes(int count) {
        byte[] bytes = new byte[count];
        random.nextBytes(bytes);
        return bytes;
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
