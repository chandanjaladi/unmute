package com.unmute.controller;

import com.jayway.jsonpath.JsonPath;
import com.unmute.TestMailer;
import com.unmute.mail.Mailer;
import com.unmute.model.CompanionStatus;
import com.unmute.model.User;
import com.unmute.push.PushTransport;
import com.unmute.repository.*;
import com.unmute.safety.RateLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests for talking without an account, agreeing to the terms, login limits, password resets,
 * reporting and blocking, admin review, companion approval, feedback, and alerts for away companions.
 * Emails and push messages are captured instead of sent. The user "root" is an admin here.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "unmute.admin.usernames=root")
class SafetyAndAccountTests {

    /** Creates the test class; JUnit does this. */
    SafetyAndAccountTests() {
    }

    /** Sends requests to the app without a real server. */
    @Autowired
    MockMvc mvc;

    /** Where accounts are stored. */
    @Autowired
    UserRepository users;

    /** Where sessions are stored. */
    @Autowired
    TalkSessionRepository sessions;

    /** Where reports are stored. */
    @Autowired
    ReportRepository reports;

    /** Where blocks are stored. */
    @Autowired
    BlockRepository blocks;

    /** Where feedback is stored. */
    @Autowired
    FeedbackRepository feedback;

    /** Where notifications are stored. */
    @Autowired
    NotificationRepository notifications;

    /** Where reset links are stored. */
    @Autowired
    PasswordResetTokenRepository resetTokens;

    /** Where push subscriptions are stored. */
    @Autowired
    PushSubscriptionRepository pushSubscriptions;

    /** Limits attempts; cleared before each test. */
    @Autowired
    RateLimiter rateLimiter;

    /** The app's mailer, replaced by one that keeps emails. */
    @TestBean
    Mailer mailer;

    /**
     * Supplies the replacement mailer.
     *
     * @return a mailer that keeps every email
     */
    static Mailer mailer() {
        return new TestMailer();
    }

    /** The app's push transport, replaced by one that keeps messages. */
    @TestBean
    PushTransport pushTransport;

    /**
     * Supplies the replacement push transport.
     *
     * @return a transport that keeps every message and answers 201
     */
    static PushTransport pushTransport() {
        return new CapturingTransport();
    }

    /** A push transport that keeps messages instead of sending them. */
    static class CapturingTransport implements PushTransport {

        /** The push service addresses posted to, in order. */
        final List<String> posted = new CopyOnWriteArrayList<>();

        /** Creates the transport. */
        CapturingTransport() {
        }

        /**
         * Keeps the message.
         *
         * @param endpoint the push service address
         * @param headers  the request headers
         * @param body     the encrypted body
         * @return 201, as a push service answers when it accepts a message
         */
        @Override
        public int post(String endpoint, Map<String, String> headers, byte[] body) {
            assertThat(headers.get("Authorization")).startsWith("vapid t=");
            assertThat(headers.get("Content-Encoding")).isEqualTo("aes128gcm");
            posted.add(endpoint);
            return 201;
        }
    }

    /** Starts each test with no data, no counted attempts and no captured messages. */
    @BeforeEach
    void setUp() {
        clearAll();
        users.deleteAll();
        ((TestMailer) mailer).sent.clear();
        ((CapturingTransport) pushTransport).posted.clear();
    }

    /** Clears what each test made, because other test classes delete the accounts it points at. */
    @AfterEach
    void cleanUp() {
        clearAll();
    }

    /** Deletes everything that points at accounts, in an order the foreign keys allow. */
    private void clearAll() {
        rateLimiter.clear();
        pushSubscriptions.deleteAll();
        resetTokens.deleteAll();
        feedback.deleteAll();
        reports.deleteAll();
        blocks.deleteAll();
        notifications.deleteAll();
        sessions.deleteAll();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Signs up an account.
     *
     * @param path     the sign-up endpoint
     * @param username the username; the email is made from it
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions signup(String path, String username) throws Exception {
        return mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"%s Test","email":"%s@example.test","username":"%s","password":"correct-horse","acceptTerms":true}
                """.formatted(username, username, username)));
    }

    /**
     * Logs in.
     *
     * @param username the username
     * @param password the password
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }

    /**
     * Signs up and logs in an account.
     *
     * @param path     the sign-up endpoint
     * @param username the username
     * @return the logged-in session
     * @throws Exception if a request to the app fails
     */
    private MockHttpSession account(String path, String username) throws Exception {
        signup(path, username).andExpect(status().isCreated());
        return (MockHttpSession) login(username, "correct-horse").andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    /**
     * Makes an approved, available companion who listens in Telugu.
     *
     * @param username the username
     * @return the companion's logged-in session
     * @throws Exception if a request to the app fails
     */
    private MockHttpSession approvedCompanion(String username) throws Exception {
        MockHttpSession who = account("/api/auth/listener-signup", username);
        User u = users.findByUsername(username).orElseThrow();
        u.setPledgedAt(Instant.now());
        u.setCompanionStatus(CompanionStatus.APPROVED);
        users.save(u);
        available(who, true).andExpect(status().isOk());
        return who;
    }

    /**
     * Sets a companion's availability, listening in Telugu.
     *
     * @param who       the companion's login
     * @param available true to go available
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions available(MockHttpSession who, boolean available) throws Exception {
        return mvc.perform(put("/api/listener/availability").session(who).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"available\":" + available + ",\"languages\":[\"Telugu\"]}"));
    }

    /**
     * Sends a POST with a JSON body.
     *
     * @param who  whose login to send it with
     * @param path the endpoint
     * @param json the body
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions postJson(MockHttpSession who, String path, String json) throws Exception {
        return mvc.perform(post(path).session(who).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /**
     * A talker books a Telugu session (sharing "Asha"), the companion takes it, and it ends.
     *
     * @param talker    the talker's login
     * @param companion the companion's login
     * @return the session's id
     * @throws Exception if a request to the app fails
     */
    private long finishedSession(MockHttpSession talker, MockHttpSession companion) throws Exception {
        long id = book(talker, null);
        postJson(companion, "/api/listener/requests/" + id + "/accept", "").andExpect(status().isOk());
        postJson(talker, "/api/sessions/" + id + "/end", "").andExpect(status().isOk());
        return id;
    }

    /**
     * A talker books a 30-minute Telugu session, sharing the name "Asha".
     *
     * @param talker      the talker's login
     * @param companionId a companion to ask for by name, or null for anyone
     * @return the session's id
     * @throws Exception if a request to the app fails
     */
    private long book(MockHttpSession talker, Long companionId) throws Exception {
        String body = postJson(talker, "/api/sessions",
                "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"Asha\",\"companionId\":" + companionId + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /**
     * Reads a companion's Listen page data.
     *
     * @param who the companion's login
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions dashboard(MockHttpSession who) throws Exception {
        return mvc.perform(get("/api/listener/dashboard").session(who));
    }

    // ------------------------------------------------------------------ guests and terms

    /**
     * Continuing as a guest makes a logged-in guest account that can book, without an email.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void guestsCanTalkWithoutAnAccount() throws Exception {
        MockHttpSession guest = (MockHttpSession) mvc.perform(post("/api/auth/guest").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"acceptTerms\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.guest").value(true))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andReturn().getRequest().getSession(false);
        mvc.perform(get("/api/auth/me").session(guest))
                .andExpect(jsonPath("$.guest").value(true))
                .andExpect(jsonPath("$.username").value(org.hamcrest.Matchers.startsWith("guest-")));
        book(guest, null);
        assertThat(users.findAll()).singleElement().satisfies(u -> assertThat(u.getTermsAcceptedAt()).isNotNull());
    }

    /**
     * Guests must agree to the terms, and have no profile or password to change.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void guestsAgreeToTheTermsAndHaveNoProfile() throws Exception {
        mvc.perform(post("/api/auth/guest").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acceptTerms\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Please agree to the Terms and the Privacy policy"));
        MockHttpSession guest = (MockHttpSession) mvc.perform(post("/api/auth/guest").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"acceptTerms\":true}"))
                .andReturn().getRequest().getSession(false);
        mvc.perform(put("/api/auth/me").session(guest).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"G\",\"email\":\"g@example.test\"}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Signing up needs agreeing to the terms, and records when.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void signingUpNeedsTheTerms() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"A","email":"a@example.test","username":"asha","password":"correct-horse"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Please agree to the Terms and the Privacy policy"));
        signup("/api/auth/signup", "asha").andExpect(status().isCreated());
        assertThat(users.findByUsername("asha").orElseThrow().getTermsAcceptedAt()).isNotNull();
    }

    // ------------------------------------------------------------------ login limits and suspension

    /**
     * After ten wrong passwords in a row, login is refused for a while, even with the right one.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void repeatedWrongPasswordsAreSlowedDown() throws Exception {
        signup("/api/auth/signup", "asha");
        for (int i = 0; i < 10; i++) {
            login("asha", "wrong-password").andExpect(status().isUnauthorized());
        }
        login("asha", "correct-horse").andExpect(status().isTooManyRequests());
    }

    // ------------------------------------------------------------------ password reset

    /**
     * "Forgot password?" emails a link that sets a new password, once.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void forgottenPasswordsCanBeReset() throws Exception {
        signup("/api/auth/signup", "asha");
        postJson(new MockHttpSession(), "/api/auth/forgot-password", "{\"email\":\"ASHA@example.test\"}")
                .andExpect(status().isNoContent());

        List<TestMailer.Sent> sent = ((TestMailer) mailer).sent;
        assertThat(sent).singleElement().satisfies(m -> {
            assertThat(m.to()).isEqualTo("asha@example.test");
            assertThat(m.subject()).isEqualTo("Reset your Unmute password");
        });
        Matcher link = Pattern.compile("/reset-password\\?token=([A-Za-z0-9_-]+)").matcher(sent.get(0).text());
        assertThat(link.find()).isTrue();
        String token = link.group(1);
        // Only a hash is stored, never the token itself.
        assertThat(resetTokens.findAll()).singleElement().satisfies(t -> assertThat(t.getTokenHash()).isNotEqualTo(token));

        String reset = "{\"token\":\"" + token + "\",\"newPassword\":\"battery-staple\"}";
        postJson(new MockHttpSession(), "/api/auth/reset-password", reset).andExpect(status().isNoContent());
        login("asha", "battery-staple").andExpect(status().isOk());
        postJson(new MockHttpSession(), "/api/auth/reset-password", reset)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This reset link doesn't work any more. Ask for a new one."));
    }

    /**
     * Asking for a link for an unknown email answers the same, and sends nothing.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void resetRequestsDontRevealWhoHasAnAccount() throws Exception {
        postJson(new MockHttpSession(), "/api/auth/forgot-password", "{\"email\":\"nobody@example.test\"}")
                .andExpect(status().isNoContent());
        assertThat(((TestMailer) mailer).sent).isEmpty();
    }

    /**
     * An expired reset link doesn't work.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void expiredResetLinksDontWork() throws Exception {
        signup("/api/auth/signup", "asha");
        postJson(new MockHttpSession(), "/api/auth/forgot-password", "{\"email\":\"asha@example.test\"}");
        Matcher link = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(((TestMailer) mailer).sent.get(0).text());
        assertThat(link.find()).isTrue();
        resetTokens.findAll().forEach(t -> {
            t.setExpiresAt(Instant.now().minusSeconds(1));
            resetTokens.save(t);
        });
        postJson(new MockHttpSession(), "/api/auth/reset-password",
                "{\"token\":\"" + link.group(1) + "\",\"newPassword\":\"battery-staple\"}")
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ companion approval

    /**
     * New companions can't go available until they've taken the pledge and an admin approved them, and
     * they're emailed the outcome.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void newCompanionsNeedThePledgeAndApproval() throws Exception {
        MockHttpSession lena = account("/api/auth/listener-signup", "lena");
        MockHttpSession root = account("/api/auth/signup", "root");
        mvc.perform(get("/api/auth/me").session(lena))
                .andExpect(jsonPath("$.companionStatus").value("pending"))
                .andExpect(jsonPath("$.pledged").value(false));
        available(lena, true).andExpect(status().isForbidden());

        Long id = users.findByUsername("lena").orElseThrow().getId();
        postJson(root, "/api/admin/companions/" + id, "{\"approve\":true}").andExpect(status().isConflict());

        postJson(lena, "/api/listener/pledge", "{\"agree\":true}").andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/companions").session(root))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("lena"));
        postJson(root, "/api/admin/companions/" + id, "{\"approve\":true}").andExpect(status().isNoContent());

        assertThat(((TestMailer) mailer).sent).singleElement()
                .satisfies(m -> assertThat(m.subject()).isEqualTo("You're approved as an Unmute companion"));
        available(lena, true).andExpect(status().isOk());
    }

    /**
     * Only admins can use the review pages.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void onlyAdminsCanReview() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        MockHttpSession root = account("/api/auth/signup", "root");
        mvc.perform(get("/api/admin/reports").session(asha)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reports").session(root)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(root)).andExpect(jsonPath("$.admin").value(true));
        mvc.perform(get("/api/auth/me").session(asha)).andExpect(jsonPath("$.admin").value(false));
    }

    // ------------------------------------------------------------------ reports, blocks, suspension

    /**
     * Reporting goes to the admins once per session; suspending the reported account logs it out and
     * keeps it out.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void reportsReachAdminsWhoCanSuspend() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        MockHttpSession lena = approvedCompanion("lena");
        MockHttpSession root = account("/api/auth/signup", "root");
        long id = finishedSession(asha, lena);

        String report = "{\"reason\":\"HARASSMENT\",\"details\":\"Was rude\",\"alsoBlock\":false}";
        postJson(asha, "/api/sessions/" + id + "/report", report).andExpect(status().isCreated());
        postJson(asha, "/api/sessions/" + id + "/report", report).andExpect(status().isConflict());

        String reports = mvc.perform(get("/api/admin/reports").session(root))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].reason").value("harassment"))
                .andExpect(jsonPath("$[0].reporterRole").value("talker"))
                .andExpect(jsonPath("$[0].reported.username").value("lena"))
                .andReturn().getResponse().getContentAsString();
        long reportId = ((Number) JsonPath.read(reports, "$[0].id")).longValue();

        postJson(root, "/api/admin/reports/" + reportId + "/review", "{\"action\":\"suspend\",\"note\":\"Confirmed\"}")
                .andExpect(jsonPath("$.status").value("actioned"));
        dashboard(lena).andExpect(status().isForbidden()); // logged out on the next request
        login("lena", "correct-horse").andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reports").session(root)).andExpect(jsonPath("$", hasSize(0)));
    }

    /**
     * Blocked pairs are never matched again, in either direction, and can be unblocked.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void blockedPeopleAreNeverMatched() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        MockHttpSession lena = approvedCompanion("lena");
        long first = finishedSession(asha, lena);

        String block = postJson(lena, "/api/sessions/" + first + "/block", "")
                .andExpect(jsonPath("$.label").value("Asha"))
                .andReturn().getResponse().getContentAsString();
        long blockId = ((Number) JsonPath.read(block, "$.id")).longValue();

        // Asha can't ask for Lena by name...
        Long lenaId = users.findByUsername("lena").orElseThrow().getId();
        postJson(asha, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"\",\"companionId\":" + lenaId + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("That companion isn't available. Choose anyone instead."));
        // ...and an open request from her never reaches Lena.
        book(asha, null);
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(0)));

        mvc.perform(get("/api/blocks").session(lena)).andExpect(jsonPath("$", hasSize(1)));
        postJson(lena, "/api/blocks/" + blockId + "/remove", "").andExpect(status().isNoContent());
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(1)));
    }

    /**
     * Reporting with "also block" does both.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void reportingCanAlsoBlock() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        MockHttpSession lena = approvedCompanion("lena");
        long id = finishedSession(asha, lena);
        postJson(asha, "/api/sessions/" + id + "/report", "{\"reason\":\"UNSAFE\",\"details\":\"\",\"alsoBlock\":true}")
                .andExpect(status().isCreated());
        mvc.perform(get("/api/blocks").session(asha))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].label").value("lena")); // Lena's first name, as Asha knew her
    }

    // ------------------------------------------------------------------ feedback

    /**
     * After a session, each person can say how it felt; talkers' ratings become the companion's average.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void feedbackBecomesTheCompanionsRating() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        MockHttpSession lena = approvedCompanion("lena");
        long id = finishedSession(asha, lena);

        postJson(asha, "/api/sessions/" + id + "/feedback", "{\"rating\":4,\"comment\":\"Kind\"}")
                .andExpect(status().isNoContent());
        postJson(asha, "/api/sessions/" + id + "/feedback", "{\"rating\":5,\"comment\":\"\"}")
                .andExpect(status().isNoContent()); // giving it again replaces it
        postJson(lena, "/api/sessions/" + id + "/feedback", "{\"rating\":3}").andExpect(status().isNoContent());
        postJson(asha, "/api/sessions/" + id + "/feedback", "{\"rating\":9}").andExpect(status().isBadRequest());

        mvc.perform(get("/api/sessions/" + id).session(asha)).andExpect(jsonPath("$.myRating").value(5));
        mvc.perform(get("/api/listener/finances").session(lena))
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.ratingCount").value(1));
    }

    /**
     * Feedback waits until the session has ended.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void feedbackWaitsForTheEnd() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        long id = book(asha, null);
        postJson(asha, "/api/sessions/" + id + "/feedback", "{\"rating\":4}").andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ alerts for away companions

    /**
     * When someone asks for an away companion, every browser they subscribed gets a push alert, and they
     * get an email if they turned those on.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void awayCompanionsGetPushAndEmailAlerts() throws Exception {
        MockHttpSession asha = account("/api/auth/signup", "asha");
        MockHttpSession lena = approvedCompanion("lena");
        finishedSession(asha, lena);

        String keys = mvc.perform(get("/api/push/key").session(lena)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(keys, "$.publicKey")).hasSize(87); // 65 bytes, base64url

        var browser = com.unmute.push.WebPushCrypto.newKeyPair();
        String p256dh = com.unmute.push.WebPushCrypto.b64(com.unmute.push.WebPushCrypto.rawPublicKey(
                (java.security.interfaces.ECPublicKey) browser.getPublic()));
        String sub = "{\"endpoint\":\"https://fcm.googleapis.com/fcm/send/abc\",\"keys\":{\"p256dh\":\"" + p256dh
                + "\",\"auth\":\"AAAAAAAAAAAAAAAAAAAAAA\"}}";
        postJson(lena, "/api/push/subscriptions", sub).andExpect(status().isNoContent());
        postJson(lena, "/api/push/subscriptions", sub.replace("fcm.googleapis.com", "evil.example.test"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/listener/email-alerts").session(lena).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"emailAlerts\":true}"))
                .andExpect(jsonPath("$.emailAlerts").value(true));

        available(lena, false);
        ((TestMailer) mailer).sent.clear();
        book(asha, users.findByUsername("lena").orElseThrow().getId());

        await().untilAsserted(() -> assertThat(((CapturingTransport) pushTransport).posted)
                .containsExactly("https://fcm.googleapis.com/fcm/send/abc"));
        assertThat(((TestMailer) mailer).sent).singleElement().satisfies(m -> {
            assertThat(m.to()).isEqualTo("lena@example.test");
            assertThat(m.subject()).isEqualTo("Asha asked for you on Unmute");
        });
    }

    /**
     * The voice call settings the browser needs are public.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void callSettingsArePublic() throws Exception {
        mvc.perform(get("/api/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iceServers[0].urls").value("stun:stun.l.google.com:19302"));
    }
}
