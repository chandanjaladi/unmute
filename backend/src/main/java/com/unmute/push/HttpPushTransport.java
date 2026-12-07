package com.unmute.push;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Delivers push messages over HTTPS with the JDK's HTTP client. */
@Component
public class HttpPushTransport implements PushTransport {

    /** Where problems are reported. */
    private static final Logger log = LoggerFactory.getLogger(HttpPushTransport.class);

    /** The HTTP client; never follows redirects, so a push service can't send the request elsewhere. */
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** Creates the transport. */
    public HttpPushTransport() {
    }

    /**
     * Posts a message to a push service.
     *
     * @param endpoint the subscription's push service address
     * @param headers  the request headers
     * @param body     the encrypted body
     * @return the push service's HTTP status, or 0 if it couldn't be reached
     */
    @Override
    public int post(String endpoint, Map<String, String> headers, byte[] body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofByteArray(body));
        headers.forEach(request::header);
        try {
            return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Couldn't reach push service: {}", e.getMessage());
            return 0;
        }
    }
}
