package com.unmute;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/**
 * The Unmute backend: a JSON API under {@code /api} for accounts, talk sessions, companion
 * matching, earnings and notifications. The React front end in {@code frontend/} calls it.
 */
@SpringBootApplication
public class UnmuteApplication {

	/** Creates the application class; Spring Boot does this on startup. */
	public UnmuteApplication() {
	}

	/**
	 * Starts the application.
	 *
	 * @param args command-line arguments, passed on to Spring Boot (for example {@code --server.port=8081})
	 */
	public static void main(String[] args) {
		SpringApplication.run(UnmuteApplication.class, args);
	}

	/**
	 * The one clock the app reads "now" from, so tests can swap in a clock they control.
	 *
	 * @return the system clock in UTC
	 */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
