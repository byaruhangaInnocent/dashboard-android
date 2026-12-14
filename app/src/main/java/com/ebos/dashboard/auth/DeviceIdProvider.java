package com.ebos.dashboard.auth;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

/** A random identifier for this installation, sent so the server can list and revoke devices. */
public final class DeviceIdProvider {

    private final SharedPreferences prefs;
    private String cached;

    public DeviceIdProvider(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences("ebos_device", Context.MODE_PRIVATE);
    }

    public synchronized String get() {
        if (cached == null) {
            cached = prefs.getString("deviceId", null);
            if (cached == null) {
                cached = UUID.randomUUID().toString();
                prefs.edit().putString("deviceId", cached).apply();
            }
        }
        return cached;
    }
}
