package com.ebos.dashboard.sync;

/** Life cycle of a queued outbound operation. Stored as text in the database. */
public final class OutboxStatus {
    private OutboxStatus() { }

    /** Waiting to be sent (possibly until nextAttemptAt). */
    public static final String PENDING = "PENDING";
    /** Claimed by a running sync. Reset to PENDING if the process dies mid-sync. */
    public static final String IN_FLIGHT = "IN_FLIGHT";
    /** Accepted (or recognised as a duplicate) by the server. Kept briefly, then purged. */
    public static final String DONE = "DONE";
    /** The server permanently refused the operation. Needs user attention. */
    public static final String REJECTED = "REJECTED";
    /** The server detected a conflicting change. Needs resolution. */
    public static final String CONFLICT = "CONFLICT";
    /** Transient failures exhausted the retry budget. Needs user attention; never deleted silently. */
    public static final String FAILED = "FAILED";
}
