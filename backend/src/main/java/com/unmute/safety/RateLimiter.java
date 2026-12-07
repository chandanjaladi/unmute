package com.unmute.safety;

import com.unmute.controller.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits how often something can be tried, such as logging in, so guessing passwords or flooding
 * requests doesn't work. Counts are kept in memory per key (for example "login:203.0.113.5:asha") over
 * a sliding window, so they reset when the server restarts; one server is all this app runs on.
 */
@Component
public class RateLimiter {

    /** Recent attempt times, per key. */
    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();
    /** The clock "now" is read from. */
    private final Clock clock;

    /**
     * Creates the limiter.
     *
     * @param clock the clock "now" is read from
     */
    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Records an attempt, or refuses it if there have been too many recently.
     *
     * @param key    what is being limited and for whom, such as {@code "login:" + ip}
     * @param max    how many attempts are allowed within the window
     * @param window how far back attempts count
     * @throws ApiException 429 Too Many Requests when the limit is reached
     */
    public void check(String key, int max, Duration window) {
        Instant now = Instant.now(clock);
        Deque<Instant> times = attempts.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(window))) {
                times.pollFirst();
            }
            if (times.size() >= max) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many attempts. Please wait a few minutes and try again.");
            }
            times.addLast(now);
        }
    }

    /**
     * Forgets the attempts for a key, such as after a successful login.
     *
     * @param key the key used with {@link #check}
     */
    public void reset(String key) {
        attempts.remove(key);
    }

    /** Forgets everything; for tests. */
    public void clear() {
        attempts.clear();
    }
}
