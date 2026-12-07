package com.unmute.calls;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Passes call setup messages between the two people in a session, so their browsers can connect to
 * each other directly. The audio itself never goes through the server.
 *
 * <p>Messages are JSON with a {@code type}. From the browsers: {@code offer}, {@code answer} and
 * {@code ice} (connection details), {@code mute} (whether they muted), and {@code bye} (hanging up).
 * They're passed on unchanged to the other person. From the server: {@code ready} once both are
 * connected, with {@code initiator: true} for the talker, who starts the call; and {@code peer-left}
 * when the other person disconnects.
 */
@Component
public class CallSignalingHandler extends TextWebSocketHandler {

    /** Where problems are reported. */
    private static final Logger log = LoggerFactory.getLogger(CallSignalingHandler.class);

    /** Message types the browsers may send. */
    private static final Set<String> RELAYED = Set.of("offer", "answer", "ice", "mute", "bye");
    /** Largest message accepted, in characters; call setup messages are a few kilobytes. */
    private static final int MAX_MESSAGE = 64 * 1024;

    /** Who is connected to each session's call: session id, then side ("talker" or "companion"). */
    private final Map<Long, Map<String, WebSocketSession>> rooms = new ConcurrentHashMap<>();
    /** Reads message types. */
    private final ObjectMapper json = new ObjectMapper();

    /** Creates the handler. */
    public CallSignalingHandler() {
    }

    /**
     * Someone connected: remembers them (replacing an older connection of theirs) and, once both people
     * are there, tells both to start.
     *
     * @param ws the connection
     * @throws IOException if a message can't be sent
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession ws) throws IOException {
        Long id = (Long) ws.getAttributes().get(CallHandshakeInterceptor.SESSION_ID);
        String role = (String) ws.getAttributes().get(CallHandshakeInterceptor.ROLE);
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(ws, 5000, MAX_MESSAGE * 2);
        Map<String, WebSocketSession> room = rooms.computeIfAbsent(id, k -> new ConcurrentHashMap<>());
        WebSocketSession previous = room.put(role, safe);
        if (previous != null && previous.isOpen()) {
            previous.close(CloseStatus.NORMAL.withReason("Replaced by a newer connection"));
        }
        WebSocketSession other = room.get(other(role));
        if (other != null && other.isOpen()) {
            send(room.get("talker"), "{\"type\":\"ready\",\"initiator\":true}");
            send(room.get("companion"), "{\"type\":\"ready\",\"initiator\":false}");
        }
    }

    /**
     * A message from one person: checked, then passed on to the other.
     *
     * @param ws      the sender's connection
     * @param message the message
     * @throws IOException if it can't be passed on
     */
    @Override
    protected void handleTextMessage(WebSocketSession ws, TextMessage message) throws IOException {
        String payload = message.getPayload();
        if (payload.length() > MAX_MESSAGE) {
            ws.close(CloseStatus.TOO_BIG_TO_PROCESS);
            return;
        }
        JsonNode node;
        try {
            node = json.readTree(payload);
        } catch (IOException e) {
            return;
        }
        String type = node.path("type").asText("");
        if (!RELAYED.contains(type)) {
            return;
        }
        Long id = (Long) ws.getAttributes().get(CallHandshakeInterceptor.SESSION_ID);
        String role = (String) ws.getAttributes().get(CallHandshakeInterceptor.ROLE);
        Map<String, WebSocketSession> room = rooms.get(id);
        if (room != null) {
            send(room.get(other(role)), payload);
        }
    }

    /**
     * Someone disconnected: forgets them and tells the other person.
     *
     * @param ws     the connection that closed
     * @param status why it closed
     * @throws IOException if the other person can't be told
     */
    @Override
    public void afterConnectionClosed(WebSocketSession ws, CloseStatus status) throws IOException {
        Long id = (Long) ws.getAttributes().get(CallHandshakeInterceptor.SESSION_ID);
        String role = (String) ws.getAttributes().get(CallHandshakeInterceptor.ROLE);
        Map<String, WebSocketSession> room = rooms.get(id);
        if (room == null) {
            return;
        }
        WebSocketSession mine = room.get(role);
        // Only forget this connection if it's still the current one (not already replaced).
        if (mine != null && mine.getId().equals(ws.getId())) {
            room.remove(role);
            send(room.get(other(role)), "{\"type\":\"peer-left\"}");
        }
        if (room.isEmpty()) {
            rooms.remove(id);
        }
    }

    /**
     * The other side.
     *
     * @param role "talker" or "companion"
     * @return the opposite
     */
    private static String other(String role) {
        return "talker".equals(role) ? "companion" : "talker";
    }

    /**
     * Sends a message if the connection is open.
     *
     * @param ws   the connection, may be null
     * @param text the message
     */
    private static void send(WebSocketSession ws, String text) {
        if (ws == null || !ws.isOpen()) {
            return;
        }
        try {
            ws.sendMessage(new TextMessage(text));
        } catch (IOException | IllegalStateException e) {
            log.debug("Couldn't pass on a call message: {}", e.getMessage());
        }
    }
}
