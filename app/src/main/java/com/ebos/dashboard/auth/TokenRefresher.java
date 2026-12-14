package com.ebos.dashboard.auth;

import java.io.IOException;

/** Exchanges a refresh token for a new pair (the server rotates the refresh token every time). */
public interface TokenRefresher {

    /** The server definitively refused the refresh token: revoked, expired, reused, or account disabled. */
    class RejectedException extends Exception {
        private static final long serialVersionUID = 1L;
        public final boolean accountDisabled;

        public RejectedException(String message, boolean accountDisabled) {
            super(message);
            this.accountDisabled = accountDisabled;
        }
    }

    /** @throws IOException when the server could not be reached or answered with a transient error. */
    Tokens refresh(String refreshToken) throws IOException, RejectedException;
}
