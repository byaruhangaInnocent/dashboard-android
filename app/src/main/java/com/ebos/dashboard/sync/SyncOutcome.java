package com.ebos.dashboard.sync;

public enum SyncOutcome {
    SUCCESS,
    /** Another sync is already running in this process. */
    ALREADY_RUNNING,
    /** No connectivity. Everything stays queued. */
    OFFLINE,
    /** Sign-in required; no data was changed. */
    AUTH_REQUIRED,
    /** Account/business/device disabled; the app should wipe local data and sign out. */
    ACCOUNT_DISABLED,
    /** Permission changed; local data kept. */
    FORBIDDEN,
    /** Server busy or erroring; try again later with backoff. */
    RETRY_LATER,
    /** Protocol violation; retrying will not help until the app or server is fixed. */
    FAILED
}
