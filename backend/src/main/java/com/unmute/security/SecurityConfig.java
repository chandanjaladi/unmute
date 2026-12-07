package com.unmute.security;

import com.unmute.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

/**
 * Session-cookie auth for the React app (frontend/), which is the only client.
 *
 * <ul>
 *   <li>Logging in stores the user in the HTTP session (JSESSIONID, HttpOnly).</li>
 *   <li>Every state-changing request needs a CSRF token: the server sets an XSRF-TOKEN
 *       cookie and the client echoes it in an X-XSRF-TOKEN header.</li>
 *   <li>{@code /api/**} needs a login except the endpoints listed below.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Creates the configuration; Spring finds it through {@code @Configuration}. */
    public SecurityConfig() {
    }

    /**
     * API endpoints anyone may call without logging in: getting a CSRF token, signing up, logging in,
     * continuing as a guest, resetting a password, and the public app settings.
     */
    static final String[] PUBLIC_API = {
            "/api/auth/csrf",
            "/api/auth/signup",
            "/api/auth/listener-signup",
            "/api/auth/login",
            "/api/auth/listener-login",
            "/api/auth/guest",
            "/api/auth/forgot-password",
            "/api/auth/reset-password",
            "/api/config",
    };

    /**
     * The security rules for every request: CORS, CSRF, who may call what, and logout.
     *
     * @param http                      Spring Security's builder for the rules
     * @param securityContextRepository where the logged-in user is kept between requests (the HTTP session)
     * @param users                     where accounts are stored, to turn away suspended ones
     * @return the finished rules
     * @throws Exception if Spring Security can't build them
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            SecurityContextRepository securityContextRepository,
                                            UserRepository users) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
                        .ignoringRequestMatchers(antMatcher("/h2-console/**")))
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
                .addFilterBefore(new SuspendedAccountFilter(users), AuthorizationFilter.class)
                // The H2 console renders in frames.
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(antMatcher("/h2-console/**")).permitAll()
                        .requestMatchers(antMatchers(PUBLIC_API)).permitAll()
                        .requestMatchers(antMatcher("/api/listener/**")).hasRole("LISTENER")
                        .requestMatchers(antMatcher("/api/admin/**")).hasRole("ADMIN")
                        .requestMatchers(antMatcher("/api/**")).authenticated()
                        .anyRequest().permitAll())
                // API clients get a 401, not a redirect to a login page.
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .logout(logout -> logout
                        .logoutRequestMatcher(antMatcher(HttpMethod.POST, "/api/auth/logout"))
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                        .deleteCookies("JSESSIONID"))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable());
        return http.build();
    }

    /**
     * Turns path patterns into request matchers.
     *
     * @param patterns Ant-style paths such as {@code /api/auth/login}
     * @return one matcher per pattern, in the same order
     */
    private static RequestMatcher[] antMatchers(String... patterns) {
        RequestMatcher[] matchers =
                new RequestMatcher[patterns.length];
        for (int i = 0; i < patterns.length; i++) {
            matchers[i] = antMatcher(patterns[i]);
        }
        return matchers;
    }

    /**
     * How passwords are hashed before they're stored.
     *
     * @return a BCrypt encoder
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Checks a username and password at login, against accounts in the database.
     *
     * @param userDetailsService finds the account for a username
     * @param passwordEncoder    compares the password with the stored hash
     * @return the authentication manager the login endpoints use
     */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(passwordEncoder);
        provider.setUserDetailsService(userDetailsService);
        return new ProviderManager(provider);
    }

    /**
     * Keeps the logged-in user in the HTTP session, so the JSESSIONID cookie identifies them.
     *
     * @return the session-backed repository
     */
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * Which other web origins may call the API from a browser. Only needed when the front end is
     * served from another origin; the React dev server proxies {@code /api} instead.
     *
     * @param allowedOrigins origins from {@code unmute.cors.allowed-origins}, by default http://localhost:3000
     * @return the CORS rules for {@code /api/**}
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${unmute.cors.allowed-origins:http://localhost:3000}") List<String> allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
