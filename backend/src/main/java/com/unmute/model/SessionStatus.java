package com.unmute.model;

/** Where a talk session is in its life. */
public enum SessionStatus {
    /** Booked; waiting for a companion to accept. */
    WAITING,
    /** A companion joined; the clock is running. */
    ACTIVE,
    /** Finished after a companion joined. */
    ENDED,
    /** Called off before any companion joined. Never charged. */
    CANCELLED
}
