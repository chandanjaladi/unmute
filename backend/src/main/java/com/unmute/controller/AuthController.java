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

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    /** Hands out a CSRF token; the XSRF-TOKEN cookie is set on this response too. */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request) {
        return register(request, User.ROLE_SPEAKER);
    }

    @PostMapping("/listener-signup")
    public ResponseEntity<?> listenerSignup(@Valid @RequestBody SignupRequest request) {
        return register(request, User.ROLE_LISTENER);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest body,
                                   HttpServletRequest request, HttpServletResponse response) {
        return logIn(body, null, request, response);
    }

    @PostMapping("/listener-login")
    public ResponseEntity<?> listenerLogin(@Valid @RequestBody LoginRequest body,
                                           HttpServletRequest request, HttpServletResponse response) {
        return logIn(body, User.ROLE_LISTENER, request, response);
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName())
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(UserResponse.from(user)))
                .orElseGet(() -> error(HttpStatus.UNAUTHORIZED, "Not logged in"));
    }

    /** Updates the logged-in user's own name and email. */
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

    /** Changes the logged-in user's password. The current password must be given again. */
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

    private static ResponseEntity<?> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(message));
    }
}
