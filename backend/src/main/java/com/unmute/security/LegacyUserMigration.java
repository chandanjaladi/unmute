package com.unmute.security;

import com.unmute.model.User;
import com.unmute.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/**
 * Accounts created before passwords were hashed still hold the raw password, and general
 * signups had no role. On startup, hash those passwords and default the role to speaker,
 * so old accounts keep working. Runs again harmlessly: hashed rows are skipped.
 */
@Component
class LegacyUserMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LegacyUserMigration.class);
    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]?\\$\\d\\d\\$[./A-Za-z0-9]{53}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    LegacyUserMigration(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int hashed = 0;
        int roled = 0;
        for (User user : userRepository.findAll()) {
            boolean changed = false;
            if (user.getPassword() != null && !BCRYPT.matcher(user.getPassword()).matches()) {
                user.setPassword(passwordEncoder.encode(user.getPassword()));
                hashed++;
                changed = true;
            }
            if (user.getRole() == null) {
                user.setRole(User.ROLE_SPEAKER);
                roled++;
                changed = true;
            }
            if (changed) {
                userRepository.save(user);
            }
        }
        if (hashed > 0 || roled > 0) {
            log.info("Migrated legacy users: hashed {} plain-text passwords, set role on {}", hashed, roled);
        }
    }
}
