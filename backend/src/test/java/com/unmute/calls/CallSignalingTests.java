package com.unmute.calls;

import com.jayway.jsonpath.JsonPath;
import com.unmute.model.CompanionStatus;
import com.unmute.repository.*;
import com.unmute.safety.RateLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Instant;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the voice call WebSocket over a real server: the two people in a running session are connected,
 * told who starts, and their messages are passed between them. Nobody else can connect.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CallSignalingTests {

    /** Creates the test class; JUnit does this. */
    CallSignalingTests() {
    }

    /** The port the test server listens on. */
    @LocalServerPort
    int port;

    /** Where accounts are stored. */
    @Autowired
    UserRepository users;

    /** Where sessions are stored. */
    @Autowired
    TalkSessionRepository sessions;

    /** Where notifications are stored. */
    @Autowired
    NotificationRepository notifications;

    /** Limits attempts; cleared before each test. */
    @Autowired
    RateLimiter rateLimiter;

    /** Starts each test with no data. */
    @BeforeEach
    void setUp() {
        cleanUp();
        users.deleteAll();
    }

    /** Clears what each test made, because other test classes delete the accounts it points at. */
    @AfterEach
    void cleanUp() {
        rateLimiter.clear();
        notifications.deleteAll();
        sessions.deleteAll();
    }

    /** A logged-in person: an HTTP client that keeps their cookies. */
    final class Person {

        /** Their cookies, including the session cookie. */
        final CookieManager cookies = new CookieManager();
        /** Sends their requests. */
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

        /** Creates a person with no cookies yet. */
        Person() {
        }

        /**
         * Sends a JSON request with the CSRF token.
         *
         * @param method the HTTP method
         * @param path   the API path
         * @param json   the body
         * @return the response
         * @throws Exception if the request fails
         */
        HttpResponse<String> send(String method, String path, String json) throws Exception {
            if (cookie("XSRF-TOKEN") == null) {
                http.send(HttpRequest.newBuilder(url(path.startsWith("/api/auth/csrf") ? path : "/api/auth/csrf")).build(),
                        HttpResponse.BodyHandlers.ofString());
            }
            return http.send(HttpRequest.newBuilder(url(path))
                    .header("Content-Type", "application/json")
                    .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
                    .method(method, HttpRequest.BodyPublishers.ofString(json))
                    .build(), HttpResponse.BodyHandlers.ofString());
        }

        /**
         * Signs up and logs in.
         *
         * @param kind     "signup" or "listener-signup"
         * @param username the username
         * @throws Exception if a request fails
         */
        void join(String kind, String username) throws Exception {
            assertThat(send("POST", "/api/auth/" + kind, """
                    {"name":"%s","email":"%s@example.test","username":"%s","password":"correct-horse","acceptTerms":true}
                    """.formatted(username, username, username)).statusCode()).isEqualTo(201);
            assertThat(send("POST", "/api/auth/login",
                    "{\"username\":\"" + username + "\",\"password\":\"correct-horse\"}").statusCode()).isEqualTo(200);
        }

        /**
         * Reads one of their cookies.
         *
         * @param name the cookie's name
         * @return its value, or null
         */
        String cookie(String name) {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(c -> c.getName().equals(name)).map(HttpCookie::getValue).findFirst().orElse(null);
        }

        /**
         * Connects to a session's call.
         *
         * @param sessionId the session
         * @param inbox     where received messages go
         * @return the open connection
         */
        WebSocket connect(long sessionId, BlockingQueue<String> inbox) {
            return http.newWebSocketBuilder()
                    .header("Cookie", "JSESSIONID=" + cookie("JSESSIONID"))
                    .buildAsync(URI.create("ws://localhost:" + port + "/ws/calls?session=" + sessionId), new Collector(inbox))
                    .orTimeout(5, TimeUnit.SECONDS)
                    .join();
        }
    }

    /** Puts every text message a connection receives into a queue. */
    static final class Collector implements WebSocket.Listener {

        /** Where messages go. */
        private final BlockingQueue<String> inbox;
        /** The message being received, when it arrives in parts. */
        private final StringBuilder partial = new StringBuilder();

        /**
         * Creates the collector.
         *
         * @param inbox where messages go
         */
        Collector(BlockingQueue<String> inbox) {
            this.inbox = inbox;
        }

        /**
         * Receives (part of) a text message.
         *
         * @param ws   the connection
         * @param data the text
         * @param last whether this is the message's last part
         * @return null: ready for the next
         */
        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                inbox.add(partial.toString());
                partial.setLength(0);
            }
            ws.request(1);
            return null;
        }
    }

    /**
     * An address on the test server.
     *
     * @param path the path
     * @return the full address
     */
    private URI url(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    /**
     * Waits for the next message.
     *
     * @param inbox where messages arrive
     * @return the message
     * @throws InterruptedException if interrupted while waiting
     */
    private static String next(BlockingQueue<String> inbox) throws InterruptedException {
        String message = inbox.poll(5, TimeUnit.SECONDS);
        assertThat(message).as("a message within 5 seconds").isNotNull();
        return message;
    }

    /**
     * The two people in a running session are connected, told who starts, and can pass messages; when
     * one leaves, the other is told. Nobody else can connect.
     *
     * @throws Exception if a request or connection fails
     */
    @Test
    void theTwoPeopleInASessionCanSetUpACall() throws Exception {
        Person asha = new Person();
        asha.join("signup", "asha");
        Person lena = new Person();
        lena.join("listener-signup", "lena");
        var lenaAccount = users.findByUsername("lena").orElseThrow();
        lenaAccount.setPledgedAt(Instant.now());
        lenaAccount.setCompanionStatus(CompanionStatus.APPROVED);
        users.save(lenaAccount);
        assertThat(lena.send("PUT", "/api/listener/availability",
                "{\"available\":true,\"languages\":[\"Telugu\"]}").statusCode()).isEqualTo(200);

        String booked = asha.send("POST", "/api/sessions",
                "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"Asha\"}").body();
        long id = ((Number) JsonPath.read(booked, "$.id")).longValue();
        assertThat(lena.send("POST", "/api/listener/requests/" + id + "/accept", "").statusCode()).isEqualTo(200);

        BlockingQueue<String> ashaInbox = new LinkedBlockingQueue<>();
        BlockingQueue<String> lenaInbox = new LinkedBlockingQueue<>();
        WebSocket ashaWs = asha.connect(id, ashaInbox);
        WebSocket lenaWs = lena.connect(id, lenaInbox);

        assertThat(next(ashaInbox)).isEqualTo("{\"type\":\"ready\",\"initiator\":true}");
        assertThat(next(lenaInbox)).isEqualTo("{\"type\":\"ready\",\"initiator\":false}");

        ashaWs.sendText("{\"type\":\"offer\",\"sdp\":\"v=0...\"}", true).join();
        assertThat(next(lenaInbox)).isEqualTo("{\"type\":\"offer\",\"sdp\":\"v=0...\"}");
        lenaWs.sendText("{\"type\":\"answer\",\"sdp\":\"v=0...\"}", true).join();
        assertThat(next(ashaInbox)).isEqualTo("{\"type\":\"answer\",\"sdp\":\"v=0...\"}");
        // Anything that isn't call setup is ignored.
        lenaWs.sendText("{\"type\":\"chat\",\"text\":\"hi\"}", true).join();

        Person bob = new Person();
        bob.join("signup", "bob");
        assertThatThrownBy(() -> bob.connect(id, new LinkedBlockingQueue<>())).isNotNull();

        // The next thing Asha hears is Lena leaving: the ignored message was never passed on.
        lenaWs.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
        assertThat(next(ashaInbox)).isEqualTo("{\"type\":\"peer-left\"}");
        ashaWs.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
    }
}
