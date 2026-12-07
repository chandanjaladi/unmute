package com.unmute.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who the admins are: the usernames in {@code unmute.admin.usernames}. Admins review reports and
 * approve companions. Admin rights come only from this setting, never from anything in the app.
 */
@Component
public class Admins {

    /** Admin usernames, lower-cased. */
    private final Set<String> usernames;

    /**
     * Creates the list.
     *
     * @param usernames admin usernames from {@code unmute.admin.usernames}; empty for none
     */
    public Admins(@Value("${unmute.admin.usernames:}") List<String> usernames) {
        this.usernames = usernames.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Whether a username belongs to an admin.
     *
     * @param username the username, any case
     * @return true for admins
     */
    public boolean isAdmin(String username) {
        return username != null && usernames.contains(username.toLowerCase(Locale.ROOT));
    }
}
