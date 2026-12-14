package com.ebos.dashboard.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.SecureRandom;

/**
 * Supplies the SQLCipher passphrase: 32 random bytes, generated once, stored encrypted by a
 * Keystore key. Nothing derived from the user's password is involved.
 *
 * Known trade-off: if the Keystore key is lost (factory reset of the secure element, some OS
 * upgrades, removal of the lock screen on a few devices) the database cannot be opened and must be
 * recreated, which discards any not-yet-sent outbox events. Re-downloading synced data is automatic.
 */
public final class DatabasePassphraseProvider {

    private static final String PREFS = "ebos_dbkey";
    private static final String KEY = "passphrase";

    private final SharedPreferences prefs;
    private final KeystoreCipher cipher = new KeystoreCipher("ebos_db_key");

    public DatabasePassphraseProvider(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** A fresh copy each call (SQLCipher clears the array it is given). */
    public synchronized byte[] get() {
        String stored = prefs.getString(KEY, null);
        if (stored != null) {
            return cipher.decrypt(Base64.decode(stored, Base64.NO_WRAP));
        }
        byte[] pass = new byte[32];
        new SecureRandom().nextBytes(pass);
        prefs.edit().putString(KEY, Base64.encodeToString(cipher.encrypt(pass), Base64.NO_WRAP)).apply();
        return pass;
    }

    /** Forget the key so a new database (with a new key) can be created. */
    public synchronized void reset() {
        prefs.edit().remove(KEY).apply();
        cipher.deleteKey();
    }
}
