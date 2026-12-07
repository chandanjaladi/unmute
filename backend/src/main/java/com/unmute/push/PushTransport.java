package com.unmute.push;

import java.util.Map;

/** Delivers one encrypted push message to a push service. Swappable, so tests can capture messages. */
public interface PushTransport {

    /**
     * Posts a message.
     *
     * @param endpoint the subscription's push service address
     * @param headers  the request headers (authorization, encoding, TTL)
     * @param body     the encrypted body
     * @return the push service's HTTP status; 404 or 410 means the subscription is gone
     */
    int post(String endpoint, Map<String, String> headers, byte[] body);
}
