package com.unmute.controller;

import com.jayway.jsonpath.JsonPath;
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

@SpringBootTest
@AutoConfigureMockMvc
class SessionControllerTests {

    static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    static final int PRICE_30 = 6 * 99 + 50;

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    TalkSessionRepository sessions;

    @TestBean
    Clock clock;

    static Clock clock() {
        return new AdjustableClock();
    }

    /** A clock the tests can move. */
    static class AdjustableClock extends Clock {
        volatile Instant now = T0;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    MockHttpSession alice; // books sessions
    MockHttpSession lena;  // companion, Telugu and Hindi
    MockHttpSession leo;   // companion, Telugu

    @BeforeEach
    void setUp() throws Exception {
        sessions.deleteAll();
        users.deleteAll();
        at(T0);
        alice = account("/api/auth/signup", "/api/auth/login", "alice", "Alice Rao");
        lena = account("/api/auth/listener-signup", "/api/auth/listener-login", "lena", "Lena Das");
        leo = account("/api/auth/listener-signup", "/api/auth/listener-login", "leo", "Leo Paul");
        available(lena, "Telugu", "Hindi");
        available(leo, "Telugu");
    }

    @AfterEach
    void cleanUp() {
        // Other test classes delete users, which sessions point at.
        sessions.deleteAll();
    }

    // ------------------------------------------------------------------ helpers

    private void at(Instant instant) {
        ((AdjustableClock) clock).now = instant;
    }

    private void after(Duration d) {
        at(T0.plus(d));
    }

    private MockHttpSession account(String signup, String login, String username, String name) throws Exception {
        mvc.perform(post(signup).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s@example.test","username":"%s","password":"correct-horse"}
                                """.formatted(name, username, username)))
                .andExpect(status().isCreated());
        return (MockHttpSession) mvc.perform(post(login).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private void available(MockHttpSession who, String... languages) throws Exception {
        mvc.perform(put("/api/listener/availability").session(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\":true,\"languages\":[\"" + String.join("\",\"", languages) + "\"]}"))
                .andExpect(status().isOk());
    }

    private ResultActions postJson(MockHttpSession who, String path, String json) throws Exception {
        return mvc.perform(post(path).session(who).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions postEmpty(MockHttpSession who, String path) throws Exception {
        return mvc.perform(post(path).session(who).with(csrf()));
    }

    private long book(String language, int minutes, Long companionId) throws Exception {
        String body = postJson(alice, "/api/sessions", """
                {"language":"%s","minutes":%d,"displayName":"Asha","companionId":%s}
                """.formatted(language, minutes, companionId))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long book(int minutes) throws Exception {
        return book("Telugu", minutes, null);
    }

    private ResultActions dashboard(MockHttpSession who) throws Exception {
        return mvc.perform(get("/api/listener/dashboard").session(who));
    }

    private ResultActions view(MockHttpSession who, long id) throws Exception {
        return mvc.perform(get("/api/sessions/" + id).session(who));
    }

    private long companionId(String username) {
        return users.findByUsername(username).orElseThrow().getId();
    }

    /** A 30-minute session Lena took at T0. */
    private long activeWithLena() throws Exception {
        long id = book(30);
        postEmpty(lena, "/api/listener/requests/" + id + "/accept").andExpect(status().isOk());
        return id;
    }

    // ------------------------------------------------------------------ matching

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

    @Test
    void onlyCompanionsWhoSpeakTheLanguageSeeTheRequest() throws Exception {
        book("Hindi", 30, null);
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(1)));
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(0)));
    }

    @Test
    void companionsWhoAreAwaySeeNothing() throws Exception {
        book(30);
        mvc.perform(put("/api/listener/availability").session(leo).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false,\"languages\":[\"Telugu\"]}"))
                .andExpect(jsonPath("$.available").value(false));
        dashboard(leo).andExpect(jsonPath("$.requests", hasSize(0)));
    }

    @Test
    void goingAvailableNeedsALanguage() throws Exception {
        mvc.perform(put("/api/listener/availability").session(leo).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":true,\"languages\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Pick at least one language you can listen in"));
    }

    @Test
    void onlyOneCompanionGetsTheSession() throws Exception {
        long id = book(30);
        postEmpty(lena, "/api/listener/requests/" + id + "/accept").andExpect(status().isOk());
        postEmpty(leo, "/api/listener/requests/" + id + "/accept").andExpect(status().isConflict());
    }

    @Test
    void aRequestNobodyIsWatchingIsDropped() throws Exception {
        long id = book(30);
        after(Duration.ofSeconds(45)); // Alice's screen stopped checking in
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(0)));
        view(alice, id).andExpect(jsonPath("$.status").value("cancelled"));
    }

    @Test
    void cancellingBeforeAnyoneJoinsIsFree() throws Exception {
        long id = book(30);
        postEmpty(alice, "/api/sessions/" + id + "/end")
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.refunded").value(true));
        dashboard(lena).andExpect(jsonPath("$.requests", hasSize(0)));
    }

    @Test
    void oneOpenSessionAtATime() throws Exception {
        book(30);
        postJson(alice, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"\"}")
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ more time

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

    @Test
    void theTalkerCanWithdrawARequest() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":5}");
        postEmpty(alice, "/api/sessions/" + id + "/extend/withdraw")
                .andExpect(jsonPath("$.pendingExtension").doesNotExist());
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}").andExpect(status().isConflict());
    }

    @Test
    void anotherCompanionCannotAnswer() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":5}");
        postJson(leo, "/api/sessions/" + id + "/extension", "{\"accept\":true}").andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ the 15% rule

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

    @Test
    void atFifteenPercentOrMoreItIsCharged() throws Exception {
        long id = activeWithLena();
        after(Duration.ofSeconds(270));
        postEmpty(alice, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.refunded").value(false));
    }

    @Test
    void addedTimeDoesNotMoveTheFreeWindow() throws Exception {
        long id = activeWithLena();
        postJson(alice, "/api/sessions/" + id + "/extend", "{\"minutes\":30}");
        postJson(lena, "/api/sessions/" + id + "/extension", "{\"accept\":true}");
        after(Duration.ofMinutes(5)); // over 15% of the 30 booked, under 15% of 60
        postEmpty(alice, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.refunded").value(false));
    }

    @Test
    void theCompanionCanEndItToo() throws Exception {
        long id = activeWithLena();
        after(Duration.ofMinutes(12));
        postEmpty(lena, "/api/sessions/" + id + "/end").andExpect(jsonPath("$.endedBy").value("companion"));
        view(alice, id).andExpect(jsonPath("$.status").value("ended"));
    }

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

    @Test
    void youCanOnlyAskForACompanionYouHaveTalkedWith() throws Exception {
        postJson(alice, "/api/sessions", """
                {"language":"Telugu","minutes":30,"displayName":"","companionId":%d}
                """.formatted(companionId("leo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You can only ask again for a companion you've talked with"));
    }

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

    @Test
    void companionsCannotBookAndTalkersCannotListen() throws Exception {
        postJson(lena, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"\"}")
                .andExpect(status().isForbidden());
        dashboard(alice).andExpect(status().isForbidden());
    }

    @Test
    void namesMayOnlyContainLetters() throws Exception {
        for (String bad : new String[]{"123", "Asha!", "  ", "R2D2"}) {
            postJson(alice, "/api/sessions", "{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"" + bad + "\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Name can only contain letters and spaces"));
        }
    }

    @Test
    void strangersCannotSeeOrEndASession() throws Exception {
        long id = book(30);
        MockHttpSession bob = account("/api/auth/signup", "/api/auth/login", "bob", "Bob");
        view(bob, id).andExpect(status().isNotFound());
        postEmpty(bob, "/api/sessions/" + id + "/end").andExpect(status().isNotFound());
        view(leo, id).andExpect(status().isNotFound()); // not taken by Leo
    }

    @Test
    void historyNeedsLogin() throws Exception {
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
    }
}
