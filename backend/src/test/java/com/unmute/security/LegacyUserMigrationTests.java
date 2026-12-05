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

@SpringBootTest
class LegacyUserMigrationTests {

    @Autowired
    LegacyUserMigration migration;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void clean() {
        userRepository.deleteAll();
    }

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
