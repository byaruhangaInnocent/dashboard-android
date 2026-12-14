package com.ebos.dashboard.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import com.ebos.dashboard.auth.TokenStore;
import com.ebos.dashboard.auth.Tokens;
import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;

/** Tokens encrypted with a Keystore key. If the key is lost, the user is simply signed out. */
public final class SecureTokenStore implements TokenStore {

    private static final String PREFS = "ebos_secure";
    private static final String KEY_TOKENS = "tokens";

    private final SharedPreferences prefs;
    private final KeystoreCipher cipher = new KeystoreCipher("ebos_token_key");
    private final Gson gson = new Gson();
    private Tokens cached;
    private boolean loaded;

    public SecureTokenStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public synchronized Tokens get() {
        if (loaded) {
            return cached;
        }
        loaded = true;
        String stored = prefs.getString(KEY_TOKENS, null);
        if (stored == null) {
            cached = null;
            return null;
        }
        try {
            byte[] json = cipher.decrypt(Base64.decode(stored, Base64.NO_WRAP));
            cached = gson.fromJson(new String(json, StandardCharsets.UTF_8), Tokens.class);
        } catch (RuntimeException e) {
            prefs.edit().remove(KEY_TOKENS).apply();
            cached = null;
        }
        return cached;
    }

    @Override
    public synchronized void save(Tokens tokens) {
        byte[] enc = cipher.encrypt(gson.toJson(tokens).getBytes(StandardCharsets.UTF_8));
        prefs.edit().putString(KEY_TOKENS, Base64.encodeToString(enc, Base64.NO_WRAP)).apply();
        cached = tokens;
        loaded = true;
    }

    @Override
    public synchronized void clear() {
        prefs.edit().remove(KEY_TOKENS).apply();
        cached = null;
        loaded = true;
    }
}
