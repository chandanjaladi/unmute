package com.unmute.calls;

import com.unmute.model.SessionStatus;
import com.unmute.model.TalkSession;
import com.unmute.repository.TalkSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.util.Map;
import java.util.Objects;

/**
 * Checks a call connection before it opens: the caller must be logged in, and be the talker or the
 * companion of a session that is running. Records which session and which side they are.
 */
@Component
public class CallHandshakeInterceptor implements HandshakeInterceptor {

    /** Attribute name for the session id. */
    static final String SESSION_ID = "sessionId";
    /** Attribute name for the caller's side: "talker" or "companion". */
    static final String ROLE = "role";

    /** Where sessions are stored. */
    private final TalkSessionRepository sessions;

    /**
     * Creates the interceptor.
     *
     * @param sessions where sessions are stored
     */
    public CallHandshakeInterceptor(TalkSessionRepository sessions) {
        this.sessions = sessions;
    }

    /**
     * Lets the connection open only for a running session's two people.
     *
     * @param request    the upgrade request, with {@code ?session=<id>}
     * @param response   the response, given a 401, 404 or 409 when refused
     * @param handler    the call handler
     * @param attributes where the session id and side are recorded for the handler
     * @return true to open the connection
     */
    @Override
    @Transactional(readOnly = true)
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                                   Map<String, Object> attributes) {
        Principal principal = request.getPrincipal();
        if (principal == null) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        String raw = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst("session");
        Long id;
        try {
            id = Long.valueOf(raw);
        } catch (NumberFormatException e) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }
        TalkSession session = sessions.findById(id).orElse(null);
        String me = principal.getName();
        boolean talker = session != null && Objects.equals(session.getOwner().getUsername(), me);
        boolean companion = session != null && session.getListener() != null
                && Objects.equals(session.getListener().getUsername(), me);
        if (!talker && !companion) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }
        if (session.getStatus() != SessionStatus.ACTIVE) {
            response.setStatusCode(HttpStatus.CONFLICT);
            return false;
        }
        attributes.put(SESSION_ID, id);
        attributes.put(ROLE, talker ? "talker" : "companion");
        return true;
    }

    /**
     * Nothing to do after the connection opens.
     *
     * @param request   the upgrade request
     * @param response  the response
     * @param handler   the call handler
     * @param exception an error during the handshake, if any
     */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
                               Exception exception) {
    }
}
