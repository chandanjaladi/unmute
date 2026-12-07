package com.unmute.security;

import com.unmute.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Ends the login of an account that was suspended while logged in: its next API request gets a 403
 * and the session is cleared. Login itself also refuses suspended accounts.
 */
final class SuspendedAccountFilter extends OncePerRequestFilter {

    /** Where accounts are stored. */
    private final UserRepository users;

    /**
     * Creates the filter.
     *
     * @param users where accounts are stored
     */
    SuspendedAccountFilter(UserRepository users) {
        this.users = users;
    }

    /**
     * Checks a logged-in caller's account isn't suspended, then passes the request on.
     *
     * @param request  the incoming request
     * @param response the response being built
     * @param chain    the rest of the filters, ending at the controller
     * @throws ServletException if a later filter or the controller fails
     * @throws IOException      if writing the response fails
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean loggedIn = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
        if (loggedIn && request.getRequestURI().startsWith("/api/")
                && users.findByUsername(auth.getName()).map(u -> u.isSuspended()).orElse(false)) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"message\":\"This account is suspended.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
