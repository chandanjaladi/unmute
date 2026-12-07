package com.unmute.service;

import java.time.Duration;

/** Prices and the free-cancel rule. The front end mirrors these numbers in session/options.js. */
public final class Pricing {

    /** Cents per 5-minute block. */
    public static final int BLOCK_CENTS = 99;
    public static final int SERVICE_FEE_CENTS = 50;

    /** Talk for less than this share of the booked time and nothing is charged. */
    public static final int FREE_PERCENT = 15;

    /** The companion's share of the time price. The service fee and the rest stay with Unmute. */
    public static final int COMPANION_PERCENT = 80;

    private Pricing() {
    }

    public static int sessionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS + SERVICE_FEE_CENTS;
    }

    /** Extra time has no second service fee. */
    public static int extensionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS;
    }

    /** How long the free window is for a booking, in whole seconds (30 min gives 270 s). */
    public static long freeSeconds(int bookedMinutes) {
        return bookedMinutes * 60L * FREE_PERCENT / 100;
    }

    /** Free when the time talked is under {@link #FREE_PERCENT}% of the time originally booked. */
    public static boolean isFree(Duration talked, int bookedMinutes) {
        return talked.toMillis() * 100 < bookedMinutes * 60_000L * FREE_PERCENT;
    }

    /** What a companion earns for this many booked minutes (30 min: $4.75). */
    public static int companionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS * COMPANION_PERCENT / 100;
    }

    /**
     * For a session that ended up free for the talker: the companion is still paid, by Unmute,
     * for each whole minute they listened, at the same rate.
     */
    public static int companionCentsForListened(Duration listened) {
        return (int) (listened.toMinutes() * BLOCK_CENTS * COMPANION_PERCENT / (5 * 100));
    }

    /**
     * What the talker pays when their companion ends the session early: the whole minutes they
     * talked, at the same rate, plus the service fee.
     */
    public static int talkedCents(Duration talked) {
        return (int) (talked.toMinutes() * BLOCK_CENTS / 5) + SERVICE_FEE_CENTS;
    }

    private static int blocks(int minutes) {
        return (minutes + 4) / 5;
    }
}
