package com.unmute;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

@SpringBootApplication
public class UnmuteApplication {

	public static void main(String[] args) {
		SpringApplication.run(UnmuteApplication.class, args);
	}

	/** One clock for "now", so tests can move time forward. */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
