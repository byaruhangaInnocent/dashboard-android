package com.ebos.dashboard.auth;

/** Where the credentials live. Production: Android-Keystore-encrypted storage. Tests: memory. */
public interface TokenStore {
    /** Null when signed out. */
    Tokens get();

    void save(Tokens tokens);

    void clear();
}
