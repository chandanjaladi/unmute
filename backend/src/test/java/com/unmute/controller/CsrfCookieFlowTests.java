package com.unmute.controller;

import com.unmute.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The real browser flow: read the XSRF-TOKEN cookie, send it back in X-XSRF-TOKEN.
 *
 * Gets its own application context because spring-security-test's csrf() helper, used by
 * the other tests, swaps the CSRF repository in the shared context for a test one.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CsrfCookieFlowTests {

    /** Creates the test class; JUnit does this. */
    CsrfCookieFlowTests() {
    }

    /** Sends requests to the app without a real server. */
    @Autowired
    MockMvc mvc;

    /** Where accounts are stored. */
    @Autowired
    UserRepository userRepository;

    /**
     * The XSRF-TOKEN cookie the server sets is accepted when sent back in the X-XSRF-TOKEN header, and a forged token is refused.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void csrfCookieFromServerIsAcceptedInHeader() throws Exception {
        userRepository.deleteAll();
        Cookie xsrf = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        assertThat(xsrf.isHttpOnly()).as("JavaScript must be able to read it").isFalse();

        mvc.perform(post("/api/auth/signup").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"a@example.test\",\"username\":\"alice\",\"password\":\"correct-horse\",\"acceptTerms\":true}"))
                .andExpect(status().isCreated());

        // A token that doesn't match the cookie is refused.
        mvc.perform(post("/api/auth/signup").cookie(xsrf).header("X-XSRF-TOKEN", "forged")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"B\",\"email\":\"b@example.test\",\"username\":\"bob\",\"password\":\"correct-horse\",\"acceptTerms\":true}"))
                .andExpect(status().isForbidden());
    }
}
