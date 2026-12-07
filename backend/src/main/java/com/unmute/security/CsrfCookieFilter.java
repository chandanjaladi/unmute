package com.unmute.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Makes sure the XSRF-TOKEN cookie is set on every response, so clients always have a token to send. */
final class CsrfCookieFilter extends OncePerRequestFilter {

    /** Creates the filter. */
    CsrfCookieFilter() {
    }

    /**
     * Loads the CSRF token, which makes Spring write the cookie, then passes the request on.
     *
     * @param request  the incoming request
     * @param response the response being built
     * @param chain    the rest of the filters, ending at the controller
     * @throws ServletException if a later filter or the controller fails
     * @throws IOException      if reading the request or writing the response fails
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken();
        }
        chain.doFilter(request, response);
    }
}
