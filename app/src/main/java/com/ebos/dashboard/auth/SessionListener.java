package com.ebos.dashboard.auth;

public interface SessionListener {
    /** Credentials are gone. @param accountDisabled true if the server disabled/removed the account or business. */
    void onSessionEnded(boolean accountDisabled);
}
