package com.unmute.controller;

import com.jayway.jsonpath.JsonPath;
import com.unmute.model.CompanionStatus;
import com.unmute.model.User;
import com.unmute.repository.BankAccountRepository;
import com.unmute.repository.BlockRepository;
import com.unmute.repository.FeedbackRepository;
import com.unmute.repository.ReportRepository;
import com.unmute.safety.RateLimiter;
import com.unmute.repository.NotificationRepository;
import com.unmute.repository.PayoutRepository;
import com.unmute.repository.TalkSessionRepository;
import com.unmute.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests for talk sessions end to end: booking, matching with companions, more time, ending and what
 * it costs, asking for the same companion again, notifications, earnings and transfers. A clock the
 * tests control stands in for real time.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SessionControllerTests {

    /** Creates the test class; JUnit does this. */
    SessionControllerTests() {
    }

    /** The moment every test starts at. */
    static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    /** What a 30-minute session costs, in cents: six 5-minute blocks plus the service fee. */
    static final int PRICE_30 = 6 * 99 + 50;

    /** Sends requests to the app without a real server. */
    @Autowired
    MockMvc mvc;

    /** Where accounts are stored. */
    @Autowired
    UserRepository users;

    /** Where sessions are stored. */
    @Autowired
    TalkSessionRepository sessions;

    /** Where notifications are stored. */
    @Autowired
    NotificationRepository notifications;

    /** Where transfers are stored. */
    @Autowired
    PayoutRepository payouts;

    /** Where reports are stored. */
    @Autowired
    ReportRepository reports;

    /** Where blocks are stored. */
    @Autowired
    BlockRepository blocks;

    /** Where feedback is stored. */
    @Autowired
    FeedbackRepository feedback;

    /** Limits attempts; cleared before each test. */
    @Autowired
    RateLimiter rateLimiter;

    /** Where payout accounts are stored. */
    @Autowired
    BankAccountRepository banks;

    /** The app's clock, replaced by an {@link AdjustableClock} the tests move. */
    @TestBean
    Clock clock;

    /**
     * Supplies the replacement clock for {@link #clock}.
     *
     * @return a new adjustable clock set to {@link #T0}
     */
    static Clock clock() {
        return new AdjustableClock();
    }

    /** A clock the tests can move. */
    static class AdjustableClock extends Clock {

        /** Creates the clock at {@link #T0}. */
        AdjustableClock() {
        }

        /** The time the clock reads; tests set it. */
        volatile Instant now = T0;

        /**
         * The clock's time zone.
         *
         * @return UTC
         */
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        /**
         * The same clock in another zone; this test clock ignores zones.
         *
         * @param zone the zone asked for
         * @return this clock
         */
        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        /**
         * The current time as set by the test.
         *
         * @return the time
         */
        @Override
        public Instant instant() {
            return now;
        }
    }

    /** Alice's login: she books sessions. */
    MockHttpSession alice;
    /** Lena's login: a companion who listens in Telugu and Hindi. */
    MockHttpSession lena;
    /** Leo's login: a companion who listens in Telugu. */
    MockHttpSession leo;

    /**
     * Starts each test at {@link #T0} with fresh accounts: Alice, and Lena and Leo available.
     *
     * @throws Exception if a request to the app fails
     */
    @BeforeEach
    void setUp() throws Exception {
        clearAll();
        users.deleteAll();
        at(T0);
        alice = account("/api/auth/signup", "/api/auth/login", "alice", "Alice Rao");
        lena = account("/api/auth/listener-signup", "/api/auth/listener-login", "lena", "Lena Das");
        leo = account("/api/auth/listener-signup", "/api/auth/listener-login", "leo", "Leo Paul");
        available(lena, "Telugu", "Hindi");
        available(leo, "Telugu");
    }

    /** Clears what each test made, because other test classes delete the accounts it points at. */
    @AfterEach
    void cleanUp() {
        // Other test classes delete users, which all of these point at.
        clearAll();
    }

    /**
     * Deletes feedback, reports, blocks, notifications, transfers, bank accounts and sessions, in an order
     * the foreign keys allow, and clears the rate limiter.
     */
    private void clearAll() {
        rateLimiter.clear();
        feedback.deleteAll();
        reports.deleteAll();
        blocks.deleteAll();
        notifications.deleteAll();
        payouts.deleteAll();
        banks.deleteAll();
        sessions.deleteAll();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Sets the app's clock.
     *
     * @param instant the time it should read
     */
    private void at(Instant instant) {
        ((AdjustableClock) clock).now = instant;
    }

    /**
     * Sets the app's clock to some time after {@link #T0}.
     *
     * @param d how long after
     */
    private void after(Duration d) {
        at(T0.plus(d));
    }

    /**
     * Signs up an account and logs it in. Companions are approved straight away.
     *
     * @param signup   the sign-up endpoint, for talking or for companions
     * @param login    the matching login endpoint
     * @param username the username; the email is made from it
     * @param name     the full name
     * @return the logged-in session, to send with later requests
     * @throws Exception if a request to the app fails
     */
    private MockHttpSession account(String signup, String login, String username, String name) throws Exception {
        mvc.perform(post(signup).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s@example.test","username":"%s","password":"correct-horse","acceptTerms":true}
                                """.formatted(name, username, username)))
                .andExpect(status().isCreated());
        // New companions wait for an admin; these tests are about sessions, so approve them here.
        users.findByUsername(username).filter(User::isListener).ifPresent(u -> {
            u.setPledgedAt(T0);
            u.setCompanionStatus(CompanionStatus.APPROVED);
            users.save(u);
        });
        return (MockHttpSession) mvc.perform(post(login).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    /**
     * Makes a companion available in some languages.
     *
     * @param who       the companion's login
     * @param languages the languages they listen in
     * @throws Exception if a request to the app fails
     */
    private void available(MockHttpSession who, String... languages) throws Exception {
        mvc.perform(put("/api/listener/availability").session(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true,\"languages\":[\"" + String.join("\",\"", languages) + "\"]}"))
                .andExpect(status().isOk());
    }

    /**
     * Sends a POST with a JSON body and a CSRF token.
     *
     * @param who  whose login to send the request with
     * @param path the endpoint
     * @param json the body
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions postJson(MockHttpSession who, String path, String json) throws Exception {
        return mvc.perform(post(path).session(who).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /**
     * Sends a POST with no body and a CSRF token.
     *
     * @param who  whose login to send the request with
     * @param path the endpoint
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions postEmpty(MockHttpSession who, String path) throws Exception {
        return mvc.perform(post(path).session(who).with(csrf()));
    }

    /**
     * Alice books a session, sharing the name "Asha".
     *
     * @param language    the language
     * @param minutes     how long
     * @param companionId a companion to ask for by name, or null for anyone
     * @return the new session's id
     * @throws Exception if a request to the app fails
     */
    private long book(String language, int minutes, Long companionId) throws Exception {
        String body = postJson(alice, "/api/sessions", """
                {"language":"%s","minutes":%d,"displayName":"Asha","companionId":%s}
                """.formatted(language, minutes, companionId))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /**
     * Alice books a Telugu session open to anyone.
     *
     * @param minutes how long
     * @return the new session's id
     * @throws Exception if a request to the app fails
     */
    private long book(int minutes) throws Exception {
        return book("Telugu", minutes, null);
    }

    /**
     * Reads a companion's Listen page data, which also counts as them checking in.
     *
     * @param who the companion's login
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions dashboard(MockHttpSession who) throws Exception {
        return mvc.perform(get("/api/listener/dashboard").session(who));
    }

    /**
     * Reads a session as one of its people sees it.
     *
     * @param who  whose login to send the request with
     * @param id  the session
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions view(MockHttpSession who, long id) throws Exception {
        return mvc.perform(get("/api/sessions/" + id).session(who));
    }

    /**
     * Looks up a companion's account id.
     *
     * @param username their username
     * @return their id
     */
    private long companionId(String username) {
        return users.findByUsername(username).orElseThrow().getId();
    }

    /**
     * Alice books a 30-minute session and Lena accepts it at {@link #T0}.
     *
     * @return the session's id
     * @throws Exception if a request to the app fails
     */
    private long activeWithLena() throws Exception {
        long id = book(30);
        postEmpty(lena, "/api/listener/requests/" + id + "/accept").andExpect(status().isOk());
        return id;
    }

    // ------------------------------------------------------------------ matching

    /**
     * A booking waits until a companion accepts it.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aBookingWaitsUntilACompanionAcceptsIt() throws Exception {
        long id = book(30);
        view(alice, id)
                .andExpect(jsonPath("$.status").value("waiting"))
                .andExpect(jsonPath("$.connectedAt").doesNotExist())
                .andExpect(jsonPath("$.amountCents").value(PRICE_30));

        dashboard(lena)
                .andExpect(jsonPath("$.requests", hasSize(1)))
                .andExpect(jsonPath("$.requests[0].displayName").value("Asha"))
                .andExpect(jsonPath("$.requests[0].direct").value(false));

        after(Duration.ofSeconds(20));
        postEmpty(lena, "/api/listener/requests/" + id + "/accept")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.role").value("companion"))
                .andExpect(jsonPath("$.companion").doesNotExist());

        view(alice, id)
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.role").value("talker"))
                .andExpect(jsonPath("$.connectedAt").value("2026-12-01T10:00:20Z"))
                .andExpect(jsonPath("$.companion.name").value("Lena"));

        // Taken: nobody else is offered it, and Lena's dashboard points at it.
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(0)));
        dashboard(lena).andExpect(jsonPath("$.activeSessionId").value(id));
    }

    /**
     * Only companions who speak the language see the request.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void onlyCompanionsWhoSpeakTheLanguageSeeTheRequest() throws Exception {
        book("Hindi", 30, null);
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(1)));
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(0)));
    }

    /**
     * Companions who are away see nothing.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void companionsWhoAreAwaySeeNothing() throws Exception {
        book(30);
        mvc.perform(put("/api/listener/availability").session(leo).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false,\"languages\":[\"Telugu\"]}"))
                .andExpect(jsonPath("$.available").value(false));
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(0)));
    }

    /**
     * Going available needs a language.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void goingAvailableNeedsALanguage() throws Exception {
        mvc.perform(put("/api/listener/availability").session(leo).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":true,\"languages\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Pick at least one language you can listen in"));
    }

    /**
     * Only one companion gets the session.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void onlyOneCompanionGetsTheSession() throws Exception {
        long id = book(30);
        postEmpty(lena, "/api/listener/requests/" + id + "/accept").andExpect(status().isOk());
        postEmpty(leo, "/api/listener/requests/" + id + "/accept").andExpect(status().isConflict());
    }

    /**
     * A request nobody is watching is dropped.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aRequestNobodyIsWatchingIsDropped() throws Exception {
        long id = book(30);
        after(Duration.ofSeconds(45)); // Alice's screen stopped checking in
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(0)));
        view(alice, id).andExpect(jsonPath("$.status").value("cancelled"));
    }

    /**
     * Cancelling before anyone joins is free.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void cancellingBeforeAnyoneJoinsIsFree() throws Exception {
        long id = book(30);
        postEmpty(alice, "/api/sessions/" + id + "/end")
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.refunded").value(true));
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(0)));
    }

    /**
     * A talker can have only one session open at a time.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void oneOpenSessionAtATime() throws Exception {
        book(30);
        postJson(alice, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"\"}")
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ more time

    /**
     * More time waits for the companion and is only charged when accepted.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void moreTimeWaitsForTheCompanionAndIsOnlyChargedWhenAccepted() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":10}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingExtension").value(10))
                .andExpect(jsonPath("$.minutes").value(30))
                .andExpect(jsonPath("$.amountCents").value(PRICE_30));

        // Asking twice while waiting isn't allowed; the talker can't answer their own request.
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":5}").andExpect(status().isConflict());
        postJson(alice, "/api/sessions/" + id + "/extension", "{\"accept\":true}").andExpect(status().isForbidden());

        view(lena, id).andExpect(jsonPath("$.pendingExtension").value(10));
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}")
                .andExpect(jsonPath("$.minutes").value(40))
                .andExpect(jsonPath("$.pendingExtension").doesNotExist());

        view(alice, id)
                .andExpect(jsonPath("$.minutes").value(40))
                .andExpect(jsonPath("$.bookedMinutes").value(30))
                .andExpect(jsonPath("$.amountCents").value(PRICE_30 + 2 * 99))
                .andExpect(jsonPath("$.lastExtension.minutes").value(10))
                .andExpect(jsonPath("$.lastExtension.accepted").value(true));
    }

    /**
     * A declined request adds nothing.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aDeclinedRequestAddsNothing() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":15}");
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":false}");
        view(alice, id)
                .andExpect(jsonPath("$.minutes").value(30))
                .andExpect(jsonPath("$.amountCents").value(PRICE_30))
                .andExpect(jsonPath("$.lastExtension.accepted").value(false));
    }

    /**
     * The talker can withdraw a request.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void theTalkerCanWithdrawARequest() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":5}");
        postEmpty(alice, "/api/sessions/" + id + "/extend/withdraw")
                .andExpect(jsonPath("$.pendingExtension").doesNotExist());
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}").andExpect(status().isConflict());
    }

    /**
     * Only the session's own companion can answer a request for more time.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void anotherCompanionCannotAnswer() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":5}");
        postJson(leo, "/api/sessions/" + id + "/extension", "{\"accept\":true}").andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ the 15% rule

    /**
     * Under fifteen percent of the booked time is free.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void underFifteenPercentOfTheBookedTimeIsFree() throws Exception {
        long id = activeWithLena(); // 30 min booked: free under 4:30
        view(alice, id).andExpect(jsonPath("$.freeSeconds").value(270));
        after(Duration.ofSeconds(269));
        postEmpty(alice, "/api/sessions/" + id + "/end")
                .andExpect(jsonPath("$.status").value("ended"))
                .andExpect(jsonPath("$.endedBy").value("talker"))
                .andExpect(jsonPath("$.refunded").value(true));
    }

    /**
     * At fifteen percent or more it is charged.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void atFifteenPercentOrMoreItIsCharged() throws Exception {
        long id = activeWithLena();
        after(Duration.ofSeconds(270));
        postEmpty(alice, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.refunded").value(false));
    }

    /**
     * Added time does not move the free window.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void addedTimeDoesNotMoveTheFreeWindow() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":30}");
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}");
        after(Duration.ofMinutes(5)); // over 15% of the 30 booked, under 15% of 60
        postEmpty(alice, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.refunded").value(false));
    }

    /**
     * When the companion ends early the talker pays only for minutes talked.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void whenTheCompanionEndsEarlyTheTalkerPaysOnlyForMinutesTalked() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(12).plusSeconds(40));
        postEmpty(lena, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.endedBy").value("companion"));
        // 12 whole minutes at 99c per 5, plus the 50c fee, instead of the full 30 minutes.
        view(alice, id)
                .andExpect(jsonPath("$.status").value("ended"))
                .andExpect(jsonPath("$.refunded").value(false))
                .andExpect(jsonPath("$.amountCents").value(12 * 99 / 5 + 50));
        view(lena, id).andExpect(jsonPath("$.earningsCents").value(12 * 99 * 80 / 500));
    }

    /**
     * When the talker ends early they pay for the time booked.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void whenTheTalkerEndsEarlyTheyPayForTheTimeBooked() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(12));
        postEmpty(alice, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.amountCents").value(PRICE_30));
        view(lena, id).andExpect(jsonPath("$.earningsCents").value(EARN_30));
    }

    /**
     * A companion ending early after added time charges only the minutes talked.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aCompanionEndingEarlyAfterAddedTimeChargesOnlyTheMinutesTalked() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":10}");
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}");
        after(Duration.ofMinutes(35));
        postEmpty(lena, "/api/sessions/" + id + "/end");
        view(alice, id).andExpect(jsonPath("$.amountCents").value(35 * 99 / 5 + 50));
    }

    /**
     * A companion ending inside the free window is still free.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aCompanionEndingInsideTheFreeWindowIsStillFree() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(3));
        postEmpty(lena, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.refunded").value(true));
    }

    /**
     * A session ends when its time is up.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aSessionEndsWhenItsTimeIsUp() throws Exception {
        long id = activeWithLena();
        after(Duration.ofHours(2));
        view(alice, id)
                .andExpect(jsonPath("$.status").value("ended"))
                .andExpect(jsonPath("$.endedBy").value("time"))
                .andExpect(jsonPath("$.endedAt").value("2026-12-01T10:30:00Z"));
        dashboard(lena).andExpect(jsonPath("$.activeSessionId").doesNotExist());
    }

    // ------------------------------------------------------------------ talk to them again

    /**
     * You can ask for the same companion again.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void youCanAskForTheSameCompanionAgain() throws Exception {
        long first = activeWithLena();
        after(Duration.ofMinutes(20));
        postEmpty(alice, "/api/sessions/" + first + "/end");

        long again = book("Telugu", 30, companionId("lena"));
        // Lena's Listen page last checked in 20 minutes ago: she shows as away until it does again.
        view(alice, again)
                .andExpect(jsonPath("$.requestedCompanion.name").value("Lena"))
                .andExpect(jsonPath("$.requestedCompanion.online").value(false));

        // Only Lena is offered it, marked as asked-for-by-name.
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(0)));
        dashboard(lena)
                .andExpect(jsonPath("$.requests", hasSize(1)))
                .andExpect(jsonPath("$.requests[0].direct").value(true));
        view(alice, again).andExpect(jsonPath("$.requestedCompanion.online").value(true));
        postEmpty(leo, "/api/listener/requests/" + again + "/accept").andExpect(status().isConflict());
        postEmpty(lena, "/api/listener/requests/" + again + "/accept").andExpect(status().isOk());
    }

    /**
     * If they decline the talker can open it to anyone.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void ifTheyDeclineTheTalkerCanOpenItToAnyone() throws Exception {
        long first = activeWithLena();
        after(Duration.ofMinutes(20));
        postEmpty(alice, "/api/sessions/" + first + "/end");
        long again = book("Telugu", 30, companionId("lena"));

        postEmpty(lena, "/api/listener/requests/" + again + "/decline").andExpect(status().isNoContent());
        view(alice, again)
                .andExpect(jsonPath("$.status").value("waiting"))
                .andExpect(jsonPath("$.requestDeclined").value(true));
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(0)));

        postEmpty(alice, "/api/sessions/" + again + "/anyone")
                .andExpect(jsonPath("$.requestedCompanion").doesNotExist());
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(1)));
    }

    /**
     * You can only ask for a companion you have talked with.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void youCanOnlyAskForACompanionYouHaveTalkedWith() throws Exception {
        postJson(alice, "/api/sessions", """
                {"language":"Telugu","minutes":30,"displayName":"","companionId":%d}
                """.formatted(companionId("leo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You can only ask again for a companion you've talked with"));
    }

    /**
     * History shows each person their own side.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void historyShowsEachPersonTheirOwnSide() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(12));
        postEmpty(alice, "/api/sessions/" + id + "/end");

        mvc.perform(get("/api/sessions").session(alice))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].role").value("talker"))
                .andExpect(jsonPath("$[0].companion.name").value("Lena"));
        mvc.perform(get("/api/sessions").session(lena))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].role").value("companion"))
                .andExpect(jsonPath("$[0].displayName").value("Asha"))
                .andExpect(jsonPath("$[0].companion").doesNotExist());
    }

    // ------------------------------------------------------------------ guards

    /**
     * Companions cannot book and talkers cannot listen.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void companionsCannotBookAndTalkersCannotListen() throws Exception {
        postJson(lena, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"\"}")
                .andExpect(status().isForbidden());
        dashboard(alice).andExpect(status().isForbidden());
    }

    /**
     * Names may only contain letters.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void namesMayOnlyContainLetters() throws Exception {
        for (String bad : new String[]{"123", "Asha!", "  ", "R2D2"}) {
            postJson(alice, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"" + bad + "\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Name can only contain letters and spaces"));
        }
    }

    /**
     * Strangers cannot see or end a session.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void strangersCannotSeeOrEndASession() throws Exception {
        long id = book(30);
        MockHttpSession bob = account("/api/auth/signup", "/api/auth/login", "bob", "Bob");
        view(bob, id).andExpect(status().isNotFound());
        postEmpty(bob, "/api/sessions/" + id + "/end").andExpect(status().isNotFound());
        view(leo, id).andExpect(status().isNotFound()); // not taken by Leo
    }

    /**
     * History needs a login.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void historyNeedsLogin() throws Exception {
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ what companions earn

    /** What a companion earns for 30 minutes, in cents: 80% of six blocks ($4.75). */
    static final int EARN_30 = 6 * 99 * 80 / 100;

    /**
     * Companions see what a request pays before accepting.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void companionsSeeWhatARequestPaysBeforeAccepting() throws Exception {
        book(30);
        dashboard(lena).andExpect(jsonPath("$.requests[0].earningsCents").value(EARN_30));
    }

    /**
     * Companions see what more time would pay.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void companionsSeeWhatMoreTimeWouldPay() throws Exception {
        long id = activeWithLena();
        view(lena, id).andExpect(jsonPath("$.earningsCents").value(EARN_30));
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":10}");
        view(lena, id).andExpect(jsonPath("$.pendingEarningsCents").value(2 * 99 * 80 / 100));
        view(alice, id).andExpect(jsonPath("$.earningsCents").doesNotExist()); // talkers don't see this
    }

    /**
     * A finished session pays the companion their share.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void aFinishedSessionPaysTheCompanionTheirShare() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":10}");
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}");
        after(Duration.ofMinutes(20));
        postEmpty(alice, "/api/sessions/" + id + "/end");
        view(lena, id).andExpect(jsonPath("$.earningsCents").value(8 * 99 * 80 / 100));
    }

    /**
     * When it ends up free the companion is still paid for the minutes listened.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void whenItEndsUpFreeTheCompanionIsStillPaidForTheMinutesListened() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(4).plusSeconds(10)); // under 15% of 30 min: free for Alice
        postEmpty(alice, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.refunded").value(true));
        view(lena, id).andExpect(jsonPath("$.earningsCents").value(4 * 99 * 80 / 500));
    }

    // ------------------------------------------------------------------ asked for while away

    /**
     * Alice finishes a session with Lena, Lena goes away, and Alice asks for Lena by name.
     *
     * @return the new request's session id
     * @throws Exception if a request to the app fails
     */
    private long askForLenaWhileAway() throws Exception {
        long first = activeWithLena();
        after(Duration.ofMinutes(20));
        postEmpty(alice, "/api/sessions/" + first + "/end");
        mvc.perform(put("/api/listener/availability").session(lena).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false,\"languages\":[\"Telugu\"]}"));
        return book("Telugu", 30, companionId("lena"));
    }

    /**
     * An away companion is notified and can still accept.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void anAwayCompanionIsNotifiedAndCanStillAccept() throws Exception {
        long id = askForLenaWhileAway();

        mvc.perform(get("/api/notifications").session(lena))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].kind").value("asked_for_you"))
                .andExpect(jsonPath("$[0].talkerName").value("Asha"))
                .andExpect(jsonPath("$[0].earningsCents").value(EARN_30))
                .andExpect(jsonPath("$[0].read").value(false))
                .andExpect(jsonPath("$[0].stillWaiting").value(true));

        // Away, Lena still sees the request made for her, and can take it.
        dashboard(lena)
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.requests", hasSize(1)))
                .andExpect(jsonPath("$.requests[0].direct").value(true));
        postEmpty(lena, "/api/listener/requests/" + id + "/accept").andExpect(status().isOk());

        mvc.perform(get("/api/notifications").session(lena)).andExpect(jsonPath("$[0].stillWaiting").value(false));
    }

    /**
     * Away companions do not see open requests.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void awayCompanionsDoNotSeeOpenRequests() throws Exception {
        askForLenaWhileAway();
        book_otherTalkerOpenRequest();
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(1))); // only the one for her
    }

    /**
     * Another talker, Bob, books an open Telugu session.
     *
     * @throws Exception if a request to the app fails
     */
    private void book_otherTalkerOpenRequest() throws Exception {
        MockHttpSession bob = account("/api/auth/signup", "/api/auth/login", "bob", "Bob");
        postJson(bob, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"\"}")
                .andExpect(status().isCreated());
    }

    /**
     * No notification when the companion is right there.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void noNotificationWhenTheCompanionIsRightThere() throws Exception {
        long first = activeWithLena();
        after(Duration.ofMinutes(20));
        postEmpty(alice, "/api/sessions/" + first + "/end");
        dashboard(lena); // Lena's Listen page is open
        book("Telugu", 30, companionId("lena"));
        mvc.perform(get("/api/notifications").session(lena)).andExpect(jsonPath("$", hasSize(0)));
    }

    /**
     * Notifications can be marked read.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void notificationsCanBeMarkedRead() throws Exception {
        askForLenaWhileAway();
        postEmpty(lena, "/api/notifications/read").andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications").session(lena)).andExpect(jsonPath("$[0].read").value(true));
    }

    // ------------------------------------------------------------------ balance and transfers

    /**
     * Lena listens to a full 30-minute session, so she has {@link #EARN_30} to her name.
     *
     * @throws Exception if a request to the app fails
     */
    private void earnAFullSession() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(30));
        postEmpty(alice, "/api/sessions/" + id + "/end");
    }

    /**
     * Saves a payout account for Lena.
     *
     * @param number the account number to send
     * @return the response, to check
     * @throws Exception if a request to the app fails
     */
    private ResultActions saveBank(String number) throws Exception {
        return mvc.perform(put("/api/listener/bank-account").session(lena).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"holderName\":\"Lena Das\",\"bankName\":\"Test Bank\",\"accountNumber\":\"" + number + "\"}"));
    }

    /**
     * Earnings become the balance.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void earningsBecomeTheBalance() throws Exception {
        earnAFullSession();
        mvc.perform(get("/api/listener/finances").session(lena))
                .andExpect(jsonPath("$.balanceCents").value(EARN_30))
                .andExpect(jsonPath("$.totalEarnedCents").value(EARN_30))
                .andExpect(jsonPath("$.companionPercent").value(80))
                .andExpect(jsonPath("$.earnings", hasSize(1)))
                .andExpect(jsonPath("$.earnings[0].displayName").value("Asha"))
                .andExpect(jsonPath("$.earnings[0].minutesListened").value(30))
                .andExpect(jsonPath("$.bank").doesNotExist());
    }

    /**
     * Only the last four of the account number are kept.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void onlyTheLastFourOfTheAccountNumberAreKept() throws Exception {
        saveBank("0000 1111 2222 3456")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.last4").value("3456"))
                .andExpect(jsonPath("$.accountNumber").doesNotExist());
        org.assertj.core.api.Assertions.assertThat(banks.findAll()).singleElement()
                .satisfies(b -> org.assertj.core.api.Assertions.assertThat(b.getLast4()).isEqualTo("3456"));
        saveBank("12-34").andExpect(status().isBadRequest());
    }

    /**
     * Transfers need a bank and cannot exceed the balance.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void transfersNeedABankAndCannotExceedTheBalance() throws Exception {
        earnAFullSession();
        postJson(lena, "/api/listener/payouts", "{\"amountCents\":200}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Add a bank account first"));
        saveBank("000011112222");
        postJson(lena, "/api/listener/payouts", "{\"amountCents\":" + (EARN_30 + 1) + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("That's more than your balance"));
        postJson(lena, "/api/listener/payouts", "{\"amountCents\":50}").andExpect(status().isBadRequest());

        postJson(lena, "/api/listener/payouts", "{\"amountCents\":300}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.last4").value("2222"));
        mvc.perform(get("/api/listener/finances").session(lena))
                .andExpect(jsonPath("$.balanceCents").value(EARN_30 - 300))
                .andExpect(jsonPath("$.paidOutCents").value(300))
                .andExpect(jsonPath("$.payouts", hasSize(1)));
    }

    /**
     * Accounts for talking have no earnings page.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void talkersHaveNoFinances() throws Exception {
        mvc.perform(get("/api/listener/finances").session(alice)).andExpect(status().isForbidden());
    }
}
