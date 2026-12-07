package com.unmute.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

import java.util.function.Supplier;

/**
 * CSRF handling for JavaScript clients, as in the Spring Security reference docs.
 * The client reads the raw token from the XSRF-TOKEN cookie and sends it back in the
 * X-XSRF-TOKEN header; server-rendered values keep BREACH protection.
 */
final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    /** Reads a raw token, as JavaScript sends it in the header. */
    private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
    /** Reads and writes masked tokens, which protect against BREACH. */
    private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

    /** Creates the handler. */
    SpaCsrfTokenRequestHandler() {
    }

    /**
     * Makes the token available to the request and loads it, so the cookie is written on this response.
     *
     * @param request   the incoming request
     * @param response  the response being built
     * @param csrfToken supplies the token for this request
     */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
        xor.handle(request, response, csrfToken);
        // Load the token now so the cookie is written on this response.
        csrfToken.get();
    }

    /**
     * Reads the token the client sent: a raw value from the header, or a masked one from a form field.
     *
     * @param request   the incoming request
     * @param csrfToken the expected token, which also names the header to read
     * @return the token value the client sent, or null if it sent none
     */
    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
        String headerValue = request.getHeader(csrfToken.getHeaderName());
        return (StringUtils.hasText(headerValue) ? plain : xor).resolveCsrfTokenValue(request, csrfToken);
    }
}
