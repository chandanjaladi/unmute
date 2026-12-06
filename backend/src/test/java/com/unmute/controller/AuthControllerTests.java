package com.unmute.controller;

import com.unmute.model.User;
import com.unmute.repository.UserRepository;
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

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void clean() {
        userRepository.deleteAll();
    }

    private static String signupJson(String username, String email) {
        return """
                {"name":"Test User","email":"%s","username":"%s","password":"correct-horse"}
                """.formatted(email, username);
    }

    private void signup(String path, String username, String email) throws Exception {
        mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson(username, email)))
                .andExpect(status().isCreated());
    }

    private MockHttpSession login(String path, String username) throws Exception {
        MvcResult result = mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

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

    @Test
    void listenerSignupSetsListenerRole() throws Exception {
        signup("/api/auth/listener-signup", "lena", "lena@example.test");
        assertThat(userRepository.findByUsername("lena").orElseThrow().getRole()).isEqualTo(User.ROLE_LISTENER);
    }

    @Test
    void signupWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson("alice", "alice@example.test")))
                .andExpect(status().isForbidden());
        assertThat(userRepository.count()).isZero();
    }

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

    @Test
    void invalidSignupIsBadRequestWithMessage() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"a@example.test\",\"username\":\"abc\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password must be 8 to 72 characters"));
    }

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

    @Test
    void loginStartsASessionThatMeRecognises() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        MockHttpSession session = login("/api/auth/login", "alice");

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void meWithoutSessionIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void speakerCannotUseListenerLogin() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        mvc.perform(post("/api/auth/listener-login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("This isn't a companion account. Choose \"I want to talk\" to log in."));
    }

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

    @Test
    void updatingProfileNeedsLogin() throws Exception {
        mvc.perform(put("/api/auth/me").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"x@example.test\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        signup("/api/auth/signup", "alice", "alice@example.test");
        MockHttpSession session = login("/api/auth/login", "alice");

        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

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

    @Test
    void changePasswordNeedsLogin() throws Exception {
        mvc.perform(put("/api/auth/password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"battery-staple\"}"))
                .andExpect(status().isUnauthorized());
    }
}
