package com.unmute.model;

/** Where a companion's application is. New companions take a pledge, then an admin reviews them. */
public enum CompanionStatus {
    /** Signed up; waiting for the pledge and an admin's review. */
    PENDING,
    /** Approved by an admin: may go available and take sessions. */
    APPROVED,
    /** Not approved by an admin. */
    DECLINED
}
