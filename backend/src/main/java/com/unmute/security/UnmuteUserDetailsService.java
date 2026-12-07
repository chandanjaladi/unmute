package com.unmute.security;

import com.unmute.model.User;
import com.unmute.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;

/** Tells Spring Security how to find an account when someone logs in. */
@Service
public class UnmuteUserDetailsService implements UserDetailsService {

    /** Where accounts are stored. */
    private final UserRepository userRepository;
    /** Who the admins are. */
    private final Admins admins;

    /**
     * Creates the service.
     *
     * @param userRepository where accounts are stored
     * @param admins         who the admins are
     */
    public UnmuteUserDetailsService(UserRepository userRepository, Admins admins) {
        this.userRepository = userRepository;
        this.admins = admins;
    }

    /**
     * Loads an account for a login attempt, with its role as a Spring Security role
     * ({@code ROLE_SPEAKER} or {@code ROLE_LISTENER}), plus {@code ROLE_ADMIN} for admins.
     *
     * @param username the username typed in
     * @return the account's username, password hash and role
     * @throws UsernameNotFoundException if there is no such account
     */
    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No user " + username));
        String role = user.getRole() == null ? User.ROLE_SPEAKER : user.getRole();
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getUsername())
                .password(user.getPassword())
                .roles(admins.isAdmin(user.getUsername())
                        ? new String[]{role.toUpperCase(Locale.ROOT), "ADMIN"}
                        : new String[]{role.toUpperCase(Locale.ROOT)})
                .build();
    }
}
