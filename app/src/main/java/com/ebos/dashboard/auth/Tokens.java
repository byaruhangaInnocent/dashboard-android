package com.ebos.dashboard.auth;

/** Access + refresh token pair with absolute expiry times (epoch ms). Immutable. */
public final class Tokens {
    public final String accessToken;
    public final long accessExpiresAtMs;
    public final String refreshToken;
    public final long refreshExpiresAtMs;

    public Tokens(String accessToken, long accessExpiresAtMs, String refreshToken, long refreshExpiresAtMs) {
        this.accessToken = accessToken;
        this.accessExpiresAtMs = accessExpiresAtMs;
        this.refreshToken = refreshToken;
        this.refreshExpiresAtMs = refreshExpiresAtMs;
    }
}
