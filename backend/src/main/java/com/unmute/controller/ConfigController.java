package com.unmute.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Settings the front end needs from the server, such as where browsers meet for voice calls. */
@RestController
public class ConfigController {

    /** STUN and TURN addresses, from {@code unmute.webrtc.ice-servers}. */
    private final List<String> iceUrls;
    /** The TURN username, if any. */
    private final String turnUsername;
    /** The TURN password, if any. */
    private final String turnCredential;

    /**
     * Creates the controller.
     *
     * @param iceUrls        STUN and TURN addresses
     * @param turnUsername   the TURN username, or blank
     * @param turnCredential the TURN password, or blank
     */
    public ConfigController(@Value("${unmute.webrtc.ice-servers:stun:stun.l.google.com:19302}") List<String> iceUrls,
                            @Value("${unmute.webrtc.turn-username:}") String turnUsername,
                            @Value("${unmute.webrtc.turn-credential:}") String turnCredential) {
        this.iceUrls = iceUrls.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
        this.turnUsername = turnUsername;
        this.turnCredential = turnCredential;
    }

    /**
     * {@code GET /api/config}: the servers browsers use to find each other for voice calls, in the shape
     * {@code RTCPeerConnection} expects.
     *
     * @return {@code {"iceServers": [{"urls": ...}, ...]}}
     */
    @GetMapping("/api/config")
    public Map<String, Object> config() {
        List<Map<String, Object>> servers = new ArrayList<>();
        for (String url : iceUrls) {
            if (url.startsWith("turn") && !turnUsername.isBlank()) {
                servers.add(Map.of("urls", url, "username", turnUsername, "credential", turnCredential));
            } else {
                servers.add(Map.of("urls", url));
            }
        }
        return Map.of("iceServers", servers);
    }
}
