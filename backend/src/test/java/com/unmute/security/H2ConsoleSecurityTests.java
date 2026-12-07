package com.unmute.security;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The H2 console's security exceptions apply only when the console is on (the dev profile). MockMvc
 * doesn't serve the console itself, so these check the security rules around its path.
 */
class H2ConsoleSecurityTests {

    /** Creates the test class; JUnit does this. */
    H2ConsoleSecurityTests() {
    }

    /** The default: console off, so its path gets the same rules as everything else. */
    @Nested
    @SpringBootTest
    @AutoConfigureMockMvc
    class ConsoleOff {

        /** Creates the test class; JUnit does this. */
        ConsoleOff() {
        }

        /** Sends requests to the app without a real server. */
        @Autowired
        MockMvc mvc;

        /**
         * Pages may not be framed, and the console's path needs a CSRF token like any other form post.
         *
         * @throws Exception if a request to the app fails
         */
        @Test
        void noFramingAndNoCsrfException() throws Exception {
            mvc.perform(get("/api/auth/csrf"))
                    .andExpect(header().string("X-Frame-Options", "DENY"));
            mvc.perform(post("/h2-console/login.do"))
                    .andExpect(status().isForbidden());
        }
    }

    /** The dev profile: console on, so it may be framed and posts to it skip the app's CSRF check. */
    @Nested
    @SpringBootTest(properties = "spring.h2.console.enabled=true")
    @AutoConfigureMockMvc
    class ConsoleOn {

        /** Creates the test class; JUnit does this. */
        ConsoleOn() {
        }

        /** Sends requests to the app without a real server. */
        @Autowired
        MockMvc mvc;

        /**
         * Same-origin framing is allowed, and a post to the console isn't refused for a missing CSRF token.
         *
         * @throws Exception if a request to the app fails
         */
        @Test
        void framingAndCsrfException() throws Exception {
            mvc.perform(get("/api/auth/csrf"))
                    .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"));
            mvc.perform(post("/h2-console/login.do"))
                    .andExpect(status().is(not(403)));
        }
    }
}
