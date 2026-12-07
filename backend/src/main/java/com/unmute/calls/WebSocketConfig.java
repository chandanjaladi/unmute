package com.unmute.calls;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.List;

/** Opens the WebSocket the two browsers in a voice call use to find each other: {@code /ws/calls}. */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    /** Passes call setup messages between the two people in a session. */
    private final CallSignalingHandler handler;
    /** Lets only a session's two people connect, and only while it's running. */
    private final CallHandshakeInterceptor interceptor;
    /** Other web origins allowed to connect; the app's own origin always is. */
    private final List<String> allowedOrigins;

    /**
     * Creates the configuration.
     *
     * @param handler        passes call setup messages between the two people in a session
     * @param interceptor    lets only a session's two people connect
     * @param allowedOrigins {@code unmute.cors.allowed-origins}
     */
    public WebSocketConfig(CallSignalingHandler handler, CallHandshakeInterceptor interceptor,
                           @Value("${unmute.cors.allowed-origins:http://localhost:3000}") List<String> allowedOrigins) {
        this.handler = handler;
        this.interceptor = interceptor;
        this.allowedOrigins = allowedOrigins;
    }

    /**
     * Registers {@code /ws/calls}.
     *
     * @param registry where WebSocket endpoints are registered
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/calls")
                .addInterceptors(interceptor)
                .setAllowedOrigins(allowedOrigins.toArray(String[]::new));
    }
}
