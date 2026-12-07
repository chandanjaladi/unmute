package com.unmute.controller;

import com.unmute.model.User;
import com.unmute.repository.UserRepository;
import com.unmute.safety.RateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tests for sign-up, login, logout, profile and password changes ({@link AuthController}). */
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTests {

    /** Creates the test class; JUnit does this. */
    AuthControllerTests() {
    }

    /** Sends requests to the app without a real server. */
    @Autowired
    MockMvc mvc;

    /** Where accounts are stored. */
    @Autowired
    UserRepository userRepository;

    /** Used to check password hashes. */
    @Autowired
    PasswordEncoder passwordEncoder;

    /** Limits attempts; cleared before each test so tests don't add up to a limit. */
    @Autowired
    RateLimiter rateLimiter;

    /** Starts each test with no accounts and no counted attempts. */
    @BeforeEach
    void clean() {
        rateLimiter.clear();
        userRepository.deleteAll();
    }

    /**
     * The JSON body for a sign-up, with a fixed name and password.
     *
     * @param username the username
     * @param email    the email address
     * @return the request body
     */
    private static String signupJson(String username, String email) {
        return """
                {"name":"Test User","email":"%s","username":"%s","password":"correct-horse","acceptTerms":true}
                """.formatted(email, username);
    }

    /**
     * Signs up an account and checks it was created.
     *
     * @param path     the sign-up endpoint, for talking or for companions
     * @param username the username
     * @param email    the email address
     * @throws Exception if a request to the app fails
     */
    private void signup(String path, String username, String email) throws Exception {
        mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson(username, email)))
                .andExpect(status().isCreated());
    }

    /**
     * Logs in with the fixed test password and checks it worked.
     *
     * @param path     the login endpoint, for talking or for companions
     * @param username the username
     * @return the logged-in session, to send with later requests
     * @throws Exception if a request to the app fails
     */
    private MockHttpSession login(String path, String username) throws Exception {
        MvcResult result = mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    /**
     * Signing up stores a BCrypt hash of the password and never returns the password.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void signupHashesPasswordAndNeverReturnsIt() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("alice", "alice@example.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value(User.ROLE_SPEAKER))
                .andExpect(jsonPath("$.password").doesNotExist());

        User stored = userRepository.findByUsername("alice").orElseThrow();
        assertThat(stored.getPassword()).startsWith("$2").isNotEqualTo("correct-horse");
        assertThat(passwordEncoder.matches("correct-horse", stored.getPassword())).isTrue();
    }

    /**
     * Companion sign-up gives the account the listener role.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void listenerSignupSetsListenerRole() throws Exception {
        signup("/api/auth/listener-signup", "lena", "lena@example.test");
        assertThat(userRepository.findByUsername("lena").orElseThrow().getRole()).isEqualTo(User.ROLE_LISTENER);
    }

    /**
     * A sign-up without a CSRF token is refused.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void signupWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("alice", "alice@example.test")))
                .andExpect(status().isForbidden());
        assertThat(userRepository.count()).isZero();
    }

    /**
     * A username or email that is already used answers 409 Conflict.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void duplicateUsernameOrEmailIsConflict() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("alice", "other@example.test")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Username already taken"));
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("alice2", "alice@example.test")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already in use"));
    }

    /**
     * An invalid sign-up answers 400 with a message saying what is wrong.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void invalidSignupIsBadRequestWithMessage() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"a@example.test\",\"username\":\"abc\",\"password\":\"short\",\"acceptTerms\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password must be 8 to 72 characters"));
    }

    /**
     * Wrong password and unknown user get the same answer.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void wrongPasswordAndUnknownUserGetTheSameAnswer() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        for (String body : new String[]{
                "{\"username\":\"alice\",\"password\":\"wrong-password\"}",
                "{\"username\":\"nobody\",\"password\":\"correct-horse\"}"}) {
            mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid username or password"));
        }
    }

    /**
     * Logging in starts a session that {@code /api/auth/me} recognises.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void loginStartsASessionThatMeRecognises() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        MockHttpSession session = login("/api/auth/login", "alice");

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    /**
     * {@code /api/auth/me} without a login answers 401.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void meWithoutSessionIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    /**
     * An account for talking cannot log in through the companion login.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void speakerCannotUseListenerLogin() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        mvc.perform(post("/api/auth/listener-login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("This isn't a companion account. Choose \"I want to talk\" to log in."));
    }

    /**
     * People can change only their own name and email, and not to an email someone else uses.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void usersUpdateOnlyTheirOwnProfile() throws Exception {
        signup("/api/auth/listener-signup", "lena", "lena@example.test");
        signup("/api/auth/listener-signup", "otto", "otto@example.test");
        MockHttpSession lena = login("/api/auth/listener-login", "lena");

        // A username in the body is ignored: the session decides whose profile changes.
        mvc.perform(put("/api/auth/me").session(lena).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"otto\",\"name\":\"Lena L\",\"email\":\"lena.new@example.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("lena"))
                .andExpect(jsonPath("$.email").value("lena.new@example.test"));

        assertThat(userRepository.findByUsername("otto").orElseThrow().getEmail()).isEqualTo("otto@example.test");

        mvc.perform(put("/api/auth/me").session(lena).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Lena\",\"email\":\"otto@example.test\"}"))
                .andExpect(status().isConflict());
    }

    /**
     * Accounts for talking can change their profile too, not just companions.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void speakersCanUpdateTheirProfileToo() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        MockHttpSession speaker = login("/api/auth/login", "alice");
        mvc.perform(put("/api/auth/me").session(speaker).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alice A\",\"email\":\"alice@example.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice A"));
    }

    /**
     * Changing a profile needs a login.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void updatingProfileNeedsLogin() throws Exception {
        mvc.perform(put("/api/auth/me").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"x@example.test\"}"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Logging out ends the login.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void logoutEndsTheSession() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        MockHttpSession session = login("/api/auth/login", "alice");

        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Changing the password needs the current one, and a valid new one.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void changePasswordNeedsTheCurrentOne() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        MockHttpSession session = login("/api/auth/login", "alice");

        mvc.perform(put("/api/auth/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-one\",\"newPassword\":\"battery-staple\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        mvc.perform(put("/api/auth/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"correct-horse\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/auth/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"correct-horse\",\"newPassword\":\"battery-staple\"}"))
                .andExpect(status().isNoContent());

        assertThat(passwordEncoder.matches("battery-staple",
                userRepository.findByUsername("alice").orElseThrow().getPassword())).isTrue();
    }

    /**
     * Changing the password needs a login.
     *
     * @throws Exception if a request to the app fails
     */
    @Test
    void changePasswordNeedsLogin() throws Exception {
        mvc.perform(put("/api/auth/password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"battery-staple\"}"))
                .andExpect(status().isUnauthorized());
    }
}
