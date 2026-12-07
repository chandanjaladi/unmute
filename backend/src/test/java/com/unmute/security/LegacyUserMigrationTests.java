package com.unmute.security;

import com.unmute.model.User;
import com.unmute.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests for {@link LegacyUserMigration}, which fixes up accounts from before passwords were hashed. */
@SpringBootTest
class LegacyUserMigrationTests {

    /** Creates the test class; JUnit does this. */
    LegacyUserMigrationTests() {
    }

    /** The migration under test. */
    @Autowired
    LegacyUserMigration migration;

    /** Where accounts are stored. */
    @Autowired
    UserRepository userRepository;

    /** Used to make and check password hashes. */
    @Autowired
    PasswordEncoder passwordEncoder;

    /** Starts each test with no accounts. */
    @BeforeEach
    void clean() {
        userRepository.deleteAll();
    }

    /**
     * The migration hashes plain-text passwords and gives accounts with no role the speaker role; running it twice changes nothing more.
     */
    @Test
    void hashesPlainTextPasswordsAndDefaultsRole() {
        userRepository.save(User.builder().username("old").email("old@example.test").password("hunter2").build());
        String alreadyHashed = passwordEncoder.encode("new-password");
        userRepository.save(User.builder().username("new").email("new@example.test")
                .password(alreadyHashed).role(User.ROLE_LISTENER).build());

        migration.run(new DefaultApplicationArguments());
        migration.run(new DefaultApplicationArguments()); // running twice changes nothing more

        User old = userRepository.findByUsername("old").orElseThrow();
        assertThat(passwordEncoder.matches("hunter2", old.getPassword())).isTrue();
        assertThat(old.getRole()).isEqualTo(User.ROLE_SPEAKER);

        User fresh = userRepository.findByUsername("new").orElseThrow();
        assertThat(fresh.getPassword()).isEqualTo(alreadyHashed);
        assertThat(fresh.getRole()).isEqualTo(User.ROLE_LISTENER);
    }
}
