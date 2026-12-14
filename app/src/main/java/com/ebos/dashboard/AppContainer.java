package com.ebos.dashboard;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ebos.dashboard.auth.AuthRepository;
import com.ebos.dashboard.auth.DeviceIdProvider;
import com.ebos.dashboard.auth.SessionListener;
import com.ebos.dashboard.auth.TokenStore;
import com.ebos.dashboard.data.db.EbosDatabase;
import com.ebos.dashboard.data.outbox.LocalChangeWriter;
import com.ebos.dashboard.data.sync.ChangeApplier;
import com.ebos.dashboard.data.sync.ConnectivityMonitor;
import com.ebos.dashboard.data.sync.DailyMetricApplier;
import com.ebos.dashboard.data.sync.InventoryBranchApplier;
import com.ebos.dashboard.data.sync.RoomSyncStore;
import com.ebos.dashboard.data.sync.SyncRunner;
import com.ebos.dashboard.network.ApiClient;
import com.ebos.dashboard.network.MobileApi;
import com.ebos.dashboard.network.RetrofitSyncApi;
import com.ebos.dashboard.network.RetrofitTokenRefresher;
import com.ebos.dashboard.security.DatabasePassphraseProvider;
import com.ebos.dashboard.security.SecureTokenStore;
import com.ebos.dashboard.sync.Clock;
import com.ebos.dashboard.sync.ConflictPolicy;
import com.ebos.dashboard.sync.RetryPolicy;
import com.ebos.dashboard.sync.SyncEngine;
import com.ebos.dashboard.work.SyncScheduler;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Hand-wired dependency graph (no DI framework needed at this size). Created once by EbosApp. */
public final class AppContainer implements SessionListener {

    private final Context app;
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final MutableLiveData<Boolean> sessionEnded = new MutableLiveData<>();

    private final TokenStore tokenStore;
    private final DeviceIdProvider deviceId;
    private final SyncScheduler scheduler;
    private final DatabasePassphraseProvider passphrase;
    private final ConnectivityMonitor connectivity;

    private volatile EbosDatabase db;
    private volatile AuthRepository auth;
    private volatile SyncRunner syncRunner;
    private volatile LocalChangeWriter changeWriter;

    AppContainer(Context context) {
        this.app = context.getApplicationContext();
        this.tokenStore = new SecureTokenStore(app);
        this.deviceId = new DeviceIdProvider(app);
        this.scheduler = new SyncScheduler(app);
        this.passphrase = new DatabasePassphraseProvider(app);
        this.connectivity = new ConnectivityMonitor(app);
    }

    public ExecutorService io() { return io; }
    public SyncScheduler scheduler() { return scheduler; }
    public ConnectivityMonitor connectivity() { return connectivity; }
    public LiveData<Boolean> sessionEnded() { return sessionEnded; }

    public synchronized EbosDatabase db() {
        if (db == null) {
            try {
                db = EbosDatabase.open(app, passphrase.get());
                db.getOpenHelper().getWritableDatabase(); // fail fast if the key no longer fits
            } catch (RuntimeException e) {
                // Key lost or file unreadable: start over. Synced data re-downloads; see DatabasePassphraseProvider.
                app.deleteDatabase(EbosDatabase.FILE_NAME);
                passphrase.reset();
                tokenStore.clear();
                db = EbosDatabase.open(app, passphrase.get());
            }
        }
        return db;
    }

    public synchronized AuthRepository auth() {
        if (auth == null) {
            MobileApi plain = ApiClient.createPlain();
            RetrofitTokenRefresher refresher = new RetrofitTokenRefresher(plain, deviceId.get());
            MobileApi authed = ApiClient.createAuthenticated(tokenStore, refresher, this);
            auth = new AuthRepository(db(), tokenStore, plain, authed, deviceId, scheduler);
            RoomSyncStore store = new RoomSyncStore(db(), appliers());
            SyncEngine engine = new SyncEngine(new RetrofitSyncApi(authed, deviceId.get()), store,
                    RetryPolicy.defaults(), ConflictPolicy.defaults(), Clock.SYSTEM, store.supportedEntities());
            syncRunner = new SyncRunner(db(), engine, auth);
        }
        return auth;
    }

    public SyncRunner syncRunner() {
        auth(); // builds both
        return syncRunner;
    }

    /** Entry point for future features that change business data from the phone. */
    public synchronized LocalChangeWriter changeWriter() {
        if (changeWriter == null) {
            changeWriter = new LocalChangeWriter(db(), scheduler);
        }
        return changeWriter;
    }

    private List<ChangeApplier> appliers() {
        // Later batches register sales, transactions, ... here.
        return java.util.Arrays.<ChangeApplier>asList(
                new DailyMetricApplier(db().dailyMetricDao()),
                new InventoryBranchApplier(db().inventoryDao()));
    }

    @Override
    public void onSessionEnded(boolean accountDisabled) {
        io.execute(() -> {
            auth().handleSessionEnded(accountDisabled);
            sessionEnded.postValue(accountDisabled);
        });
    }
}
