package com.unmute.push;

import com.unmute.controller.ApiException;
import com.unmute.model.PushSubscription;
import com.unmute.model.User;
import com.unmute.repository.PushSubscriptionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Web Push: keeps each browser's subscription, and sends alerts that reach people even when no Unmute
 * tab is open. Messages are encrypted for each browser and signed with the app's VAPID keys. Sending
 * happens in the background so it never slows a request down.
 */
@Service
public class PushService {

    /** Where problems are reported. */
    private static final Logger log = LoggerFactory.getLogger(PushService.class);

    /** Where subscriptions are stored. */
    private final PushSubscriptionRepository subscriptions;
    /** The app's VAPID keys. */
    private final VapidKeys keys;
    /** Delivers the messages. */
    private final PushTransport transport;
    /** The clock "now" is read from. */
    private final Clock clock;
    /** Who push services can contact about this app (the VAPID subject). */
    private final String subject;
    /** Push service host names (or endings, such as {@code .push.apple.com}) the app will post to. */
    private final List<String> allowedHosts;
    /** Makes the per-message salt. */
    private final SecureRandom random = new SecureRandom();
    /** Sends in the background. */
    private final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "web-push");
        t.setDaemon(true);
        return t;
    });

    /**
     * Creates the service.
     *
     * @param subscriptions where subscriptions are stored
     * @param keys          the app's VAPID keys
     * @param transport     delivers the messages
     * @param clock         the clock "now" is read from
     * @param publicUrl     where people open the app; used as the VAPID subject
     * @param allowedHosts  {@code unmute.push.allowed-hosts}: push services the app may post to
     */
    public PushService(PushSubscriptionRepository subscriptions, VapidKeys keys, PushTransport transport,
                       Clock clock, @Value("${unmute.public-url:http://localhost:3000}") String publicUrl,
                       @Value("${unmute.push.allowed-hosts:fcm.googleapis.com,updates.push.services.mozilla.com,.notify.windows.com,.push.apple.com}")
                       List<String> allowedHosts) {
        this.subscriptions = subscriptions;
        this.keys = keys;
        this.transport = transport;
        this.clock = clock;
        // Push services want an https URL or a mailto: address here.
        this.subject = publicUrl.startsWith("https://") ? publicUrl : "mailto:no-reply@unmute.local";
        this.allowedHosts = allowedHosts.stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).toList();
    }

    /**
     * Saves a browser's subscription for an account, replacing any earlier one from that browser.
     *
     * @param user     the account
     * @param endpoint the push service address
     * @param p256dh   the browser's public key, base64url
     * @param auth     the browser's auth secret, base64url
     * @throws ApiException 400 if the address isn't a known push service or the keys aren't valid
     */
    @Transactional
    public void subscribe(User user, String endpoint, String p256dh, String auth) {
        if (!allowed(endpoint)) {
            throw ApiException.badRequest("That isn't a push service this app can use");
        }
        try {
            WebPushCrypto.publicKeyFromRaw(WebPushCrypto.decode(p256dh));
            if (WebPushCrypto.decode(auth).length != 16) {
                throw new IllegalArgumentException();
            }
        } catch (Exception e) {
            throw ApiException.badRequest("The browser's push keys aren't valid");
        }
        PushSubscription sub = subscriptions.findByEndpoint(endpoint)
                .orElseGet(() -> PushSubscription.builder().endpoint(endpoint).build());
        sub.setUser(user);
        sub.setP256dh(p256dh);
        sub.setAuth(auth);
        sub.setCreatedAt(Instant.now(clock));
        subscriptions.save(sub);
    }

    /**
     * Removes a browser's subscription, if it belongs to the account.
     *
     * @param user     the account
     * @param endpoint the push service address
     */
    @Transactional
    public void unsubscribe(User user, String endpoint) {
        subscriptions.findByEndpoint(endpoint)
                .filter(s -> s.getUser().getId().equals(user.getId()))
                .ifPresent(subscriptions::delete);
    }

    /**
     * Sends an alert to every browser an account subscribed, in the background. Subscriptions the push
     * service says are gone are removed.
     *
     * @param user  the account
     * @param title the alert's title
     * @param body  the alert's text
     * @param url   the page to open when the alert is clicked, such as {@code /listen}
     */
    @Transactional(readOnly = true)
    public void sendTo(User user, String title, String body, String url) {
        List<PushSubscription> targets = subscriptions.findByUser(user);
        if (targets.isEmpty()) {
            return;
        }
        String json = "{\"title\":" + quote(title) + ",\"body\":" + quote(body) + ",\"url\":" + quote(url) + "}";
        for (PushSubscription sub : targets) {
            String endpoint = sub.getEndpoint();
            String p256dh = sub.getP256dh();
            String auth = sub.getAuth();
            Long id = sub.getId();
            sender.submit(() -> deliver(id, endpoint, p256dh, auth, json));
        }
    }

    /**
     * Encrypts and posts one alert, removing the subscription if the push service says it's gone.
     *
     * @param id       the subscription's id
     * @param endpoint the push service address
     * @param p256dh   the browser's public key
     * @param auth     the browser's auth secret
     * @param json     the alert as JSON
     */
    private void deliver(Long id, String endpoint, String p256dh, String auth, String json) {
        try {
            byte[] salt = new byte[16];
            random.nextBytes(salt);
            byte[] body = WebPushCrypto.encrypt(json.getBytes(StandardCharsets.UTF_8), p256dh, auth, salt,
                    WebPushCrypto.newKeyPair());
            URI uri = URI.create(endpoint);
            String audience = uri.getScheme() + "://" + uri.getHost();
            long exp = Instant.now(clock).plus(Duration.ofHours(12)).getEpochSecond();
            String token = WebPushCrypto.vapidToken(audience, subject, exp, keys.keyPair().getPrivate());
            int status = transport.post(endpoint, Map.of(
                    "Authorization", "vapid t=" + token + ", k=" + keys.publicKey(),
                    "Content-Encoding", "aes128gcm",
                    "Content-Type", "application/octet-stream",
                    "TTL", "3600",
                    "Urgency", "high"), body);
            if (status == 404 || status == 410) {
                subscriptions.deleteById(id);
            } else if (status >= 400 || status == 0) {
                log.warn("Push service answered {} for subscription {}", status, id);
            }
        } catch (RuntimeException e) {
            log.warn("Couldn't send a push alert: {}", e.getMessage());
        }
    }

    /**
     * Whether an address is an https URL on one of the allowed push services, so the app never posts
     * anywhere else.
     *
     * @param endpoint the address
     * @return true if allowed
     */
    boolean allowed(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            return "https".equals(uri.getScheme()) && !host.isEmpty() && allowedHosts.stream()
                    .anyMatch(h -> h.startsWith(".") ? host.endsWith(h) : host.equals(h));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * A string as a JSON string literal.
     *
     * @param text the text
     * @return the quoted, escaped text
     */
    private static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
