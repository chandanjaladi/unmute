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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SessionControllerTests {

    static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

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

    /** A clock the tests can set. */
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

    MockHttpSession alice;

    @BeforeEach
    void setUp() throws Exception {
        sessions.deleteAll();
        users.deleteAll();
        at(T0);
        alice = signUpAndLogIn("alice");
    }

    @AfterEach
    void cleanUp() {
        // Other test classes delete users, which sessions point at.
        sessions.deleteAll();
    }

    private void at(Instant instant) {
        ((AdjustableClock) clock).now = instant;
    }

    private MockHttpSession signUpAndLogIn(String username) throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test","email":"%s@example.test","username":"%s","password":"correct-horse"}
                                """.formatted(username, username)))
                .andExpect(status().isCreated());
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private long start(MockHttpSession who, int minutes) throws Exception {
        String body = mvc.perform(post("/api/sessions").session(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"Telugu\",\"minutes\":" + minutes + ",\"displayName\":\"Asha\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void startRecordsTheSessionAndPrice() throws Exception {
        mvc.perform(post("/api/sessions").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"Hindi\",\"minutes\":30,\"displayName\":\"\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.language").value("Hindi"))
                .andExpect(jsonPath("$.minutes").value(30))
                .andExpect(jsonPath("$.displayName").doesNotExist())
                .andExpect(jsonPath("$.amountCents").value(6 * 99 + 50))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void endingAfterTheFreeWindowCharges() throws Exception {
        long id = start(alice, 30);
        at(T0.plus(Duration.ofMinutes(12)));
        mvc.perform(post("/api/sessions/" + id + "/end").session(alice).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refunded").value(false))
                .andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/sessions").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].displayName").value("Asha"))
                .andExpect(jsonPath("$[0].endedAt").value("2026-12-01T10:12:00Z"));
    }

    @Test
    void endingInsideTheFirstFiveMinutesIsFree() throws Exception {
        long id = start(alice, 30);
        at(T0.plus(Duration.ofMinutes(4)));
        mvc.perform(post("/api/sessions/" + id + "/end").session(alice).with(csrf()))
                .andExpect(jsonPath("$.refunded").value(true));
    }

    @Test
    void endingLateIsCappedAtTheBookedTime() throws Exception {
        long id = start(alice, 10);
        at(T0.plus(Duration.ofHours(3)));
        mvc.perform(post("/api/sessions/" + id + "/end").session(alice).with(csrf()))
                .andExpect(jsonPath("$.endedAt").value("2026-12-01T10:10:00Z"));
    }

    @Test
    void extendAddsTimeAndCost() throws Exception {
        long id = start(alice, 30);
        mvc.perform(post("/api/sessions/" + id + "/extend").session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes").value(40))
                .andExpect(jsonPath("$.amountCents").value(6 * 99 + 50 + 2 * 99));
    }

    @Test
    void cannotExtendAnEndedSession() throws Exception {
        long id = start(alice, 30);
        mvc.perform(post("/api/sessions/" + id + "/end").session(alice).with(csrf()));
        mvc.perform(post("/api/sessions/" + id + "/extend").session(alice).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\":5}"))
                .andExpect(status().isConflict());
    }

    @Test
    void namesMayOnlyContainLetters() throws Exception {
        for (String bad : new String[]{"123", "Asha!", "  ", "R2D2"}) {
            mvc.perform(post("/api/sessions").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"" + bad + "\"}"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/sessions").session(alice).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"Telugu\",\"minutes\":30,\"displayName\":\"Asha Rao\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void othersCannotSeeOrEndYourSessions() throws Exception {
        long id = start(alice, 30);
        MockHttpSession bob = signUpAndLogIn("bob");
        mvc.perform(get("/api/sessions").session(bob)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/sessions/" + id + "/end").session(bob).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void historyNeedsLogin() throws Exception {
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
    }
}
