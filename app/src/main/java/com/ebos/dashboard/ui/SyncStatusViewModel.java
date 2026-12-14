package com.ebos.dashboard.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.ebos.dashboard.AppContainer;
import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.auth.AuthRepository;
import com.ebos.dashboard.data.db.entity.SessionEntity;
import com.ebos.dashboard.data.db.entity.SyncStateEntity;
import com.ebos.dashboard.work.SyncScheduler;

import java.util.List;

public class SyncStatusViewModel extends AndroidViewModel {

    private final AppContainer container;
    private final LiveData<SessionEntity> session;
    private final MediatorLiveData<SyncStatus> status = new MediatorLiveData<>();

    private Boolean online = Boolean.TRUE;
    private boolean syncing;
    private SyncStateEntity syncState;
    private int pending;
    private int attention;

    public SyncStatusViewModel(@NonNull Application application) {
        super(application);
        container = ((EbosApp) application).container();
        session = container.db().sessionDao().observe();

        LiveData<SyncStateEntity> state = Transformations.switchMap(session,
                s -> s == null ? null : container.db().syncStateDao().observe(s.tenantId));
        LiveData<Integer> pendingCount = Transformations.switchMap(session,
                s -> s == null ? null : container.db().outboxDao().observePendingCount(s.tenantId));
        LiveData<Integer> attentionCount = Transformations.switchMap(session,
                s -> s == null ? null : container.db().outboxDao().observeAttentionCount(s.tenantId));
        LiveData<List<WorkInfo>> work = WorkManager.getInstance(application)
                .getWorkInfosForUniqueWorkLiveData(SyncScheduler.NOW);

        status.addSource(container.connectivity().online(), v -> { online = v; publish(); });
        status.addSource(state, v -> { syncState = v; publish(); });
        status.addSource(pendingCount, v -> { pending = v == null ? 0 : v; publish(); });
        status.addSource(attentionCount, v -> { attention = v == null ? 0 : v; publish(); });
        status.addSource(work, infos -> {
            syncing = false;
            if (infos != null) {
                for (WorkInfo i : infos) {
                    if (i.getState() == WorkInfo.State.RUNNING) {
                        syncing = true;
                    }
                }
            }
            publish();
        });
    }

    private void publish() {
        long last = syncState == null ? 0 : syncState.lastSuccessAtMs;
        status.setValue(new SyncStatus(Boolean.TRUE.equals(online), syncing, last, pending, attention,
                System.currentTimeMillis()));
    }

    public LiveData<SyncStatus> status() { return status; }
    public LiveData<SessionEntity> session() { return session; }

    public void syncNow() {
        container.scheduler().requestSync();
    }

    public void signOut(boolean force, java.util.function.Consumer<AuthRepository.LogoutStatus> done) {
        container.io().execute(() -> {
            AuthRepository.LogoutStatus s = container.auth().logout(force);
            done.accept(s);
        });
    }
}
