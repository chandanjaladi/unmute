package com.unmute.service;

import java.time.Duration;

/** Prices and the change-of-heart rule. The front end mirrors these numbers in session/options.js. */
public final class Pricing {

    /** Cents per 5-minute block. */
    public static final int BLOCK_CENTS = 99;
    public static final int SERVICE_FEE_CENTS = 50;

    /** Ending a session within this window costs nothing. */
    public static final Duration FREE_WINDOW = Duration.ofMinutes(5);

    private Pricing() {
    }

    public static int sessionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS + SERVICE_FEE_CENTS;
    }

    /** Extra time has no second service fee. */
    public static int extensionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS;
    }

    private static int blocks(int minutes) {
        return (minutes + 4) / 5;
    }
}
