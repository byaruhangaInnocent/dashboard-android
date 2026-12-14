package com.ebos.dashboard.data.sync;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/** Live "is there a usable network" flag for the status display. (Syncing itself is gated by WorkManager.) */
public final class ConnectivityMonitor {

    private final ConnectivityManager cm;
    private final MutableLiveData<Boolean> online = new MutableLiveData<>();

    public ConnectivityMonitor(Context context) {
        cm = (ConnectivityManager) context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        online.setValue(isOnlineNow());
        cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                online.postValue(true);
            }

            @Override
            public void onLost(@NonNull Network network) {
                online.postValue(isOnlineNow());
            }
        });
    }

    public LiveData<Boolean> online() {
        return online;
    }

    private boolean isOnlineNow() {
        Network n = cm.getActiveNetwork();
        if (n == null) {
            return false;
        }
        NetworkCapabilities c = cm.getNetworkCapabilities(n);
        return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
