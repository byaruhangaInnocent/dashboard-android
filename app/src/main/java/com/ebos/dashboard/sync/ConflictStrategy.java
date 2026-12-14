package com.ebos.dashboard.sync;

public enum ConflictStrategy {
    /** The server's version replaces the local one; the user is told. Only for non-financial data. */
    SERVER_WINS,
    /** Nothing is overwritten; the operation is parked until a person decides. */
    MANUAL_REVIEW
}
