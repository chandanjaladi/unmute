package com.unmute.service;

import java.time.Duration;

/** Prices and the free-cancel rule. The front end mirrors these numbers in session/options.js. */
public final class Pricing {

    /** Cents per 5-minute block. */
    public static final int BLOCK_CENTS = 99;
    /** Charged once per session, on top of the time. Not charged again for extra time. */
    public static final int SERVICE_FEE_CENTS = 50;

    /** Talk for less than this share of the booked time and nothing is charged. */
    public static final int FREE_PERCENT = 15;

    /** The companion's share of the time price. The service fee and the rest stay with Unmute. */
    public static final int COMPANION_PERCENT = 80;

    /** Not instantiable: only static helpers. */
    private Pricing() {
    }

    /**
     * What a booking costs: the time, in 5-minute blocks, plus the service fee.
     *
     * @param minutes minutes booked
     * @return the price in cents (30 min gives 644)
     */
    public static int sessionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS + SERVICE_FEE_CENTS;
    }

    /**
     * What extra time costs. There is no second service fee.
     *
     * @param minutes minutes added
     * @return the price in cents
     */
    public static int extensionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS;
    }

    /**
     * How long the free window is for a booking.
     *
     * @param bookedMinutes minutes booked at checkout
     * @return the window in whole seconds (30 min gives 270)
     */
    public static long freeSeconds(int bookedMinutes) {
        return bookedMinutes * 60L * FREE_PERCENT / 100;
    }

    /**
     * Whether a session is free: the time talked is under {@link #FREE_PERCENT}% of the time
     * originally booked.
     *
     * @param talked        how long the talker and companion were connected
     * @param bookedMinutes minutes booked at checkout
     * @return true if nothing is charged
     */
    public static boolean isFree(Duration talked, int bookedMinutes) {
        return talked.toMillis() * 100 < bookedMinutes * 60_000L * FREE_PERCENT;
    }

    /**
     * What a companion earns for booked time: {@link #COMPANION_PERCENT}% of the time price.
     *
     * @param minutes minutes booked, including accepted extra time
     * @return the earnings in cents (30 min gives 475)
     */
    public static int companionCents(int minutes) {
        return blocks(minutes) * BLOCK_CENTS * COMPANION_PERCENT / 100;
    }

    /**
     * For a session that ended up free for the talker: the companion is still paid, by Unmute,
     * for each whole minute they listened, at the same rate. Also used when the companion ends early.
     *
     * @param listened how long they were connected
     * @return the earnings in cents
     */
    public static int companionCentsForListened(Duration listened) {
        return (int) (listened.toMinutes() * BLOCK_CENTS * COMPANION_PERCENT / (5 * 100));
    }

    /**
     * What the talker pays when their companion ends the session early: the whole minutes they
     * talked, at the same rate, plus the service fee.
     *
     * @param talked how long they were connected
     * @return the price in cents
     */
    public static int talkedCents(Duration talked) {
        return (int) (talked.toMinutes() * BLOCK_CENTS / 5) + SERVICE_FEE_CENTS;
    }

    /**
     * How many 5-minute blocks a number of minutes takes, rounding up.
     *
     * @param minutes the minutes
     * @return the number of blocks
     */
    private static int blocks(int minutes) {
        return (minutes + 4) / 5;
    }
}
