package com.ebos.dashboard.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;

import com.ebos.dashboard.AppContainer;
import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.dashboard.DashboardBuilder;
import com.ebos.dashboard.dashboard.DashboardModel;
import com.ebos.dashboard.dashboard.MetricRow;
import com.ebos.dashboard.data.db.entity.BranchEntity;
import com.ebos.dashboard.data.db.entity.DailyMetricEntity;
import com.ebos.dashboard.data.db.entity.SessionEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Feeds the dashboard from the LOCAL database only. It re-computes whenever the session, branches or
 * figures change, so a finished sync updates the screen by itself, and it works fully offline.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final AppContainer container;
    private final MediatorLiveData<DashboardModel> model = new MediatorLiveData<>();
    private final AtomicInteger sequence = new AtomicInteger();

    private SessionEntity session;
    private List<BranchEntity> branches;
    private List<DailyMetricEntity> metrics;
    private String requestedDate;

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        container = ((EbosApp) application).container();

        LiveData<SessionEntity> sessionLd = container.db().sessionDao().observe();
        LiveData<List<BranchEntity>> branchLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().branchDao().observeForTenant(s.tenantId));
        LiveData<List<DailyMetricEntity>> metricLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().dailyMetricDao().observeForTenant(s.tenantId));

        model.addSource(sessionLd, v -> { session = v; recompute(); });
        model.addSource(branchLd, v -> { branches = v; recompute(); });
        model.addSource(metricLd, v -> { metrics = v; recompute(); });
    }

    public LiveData<DashboardModel> model() {
        return model;
    }

    /** Null = all branches. Remembered on the session row so it survives restarts. */
    public void selectBranch(String branchIdOrNull) {
        container.io().execute(() -> container.db().sessionDao().selectBranch(branchIdOrNull));
    }

    /** Must be called on the main thread. Null = latest available day. */
    public void showDate(String isoDateOrNull) {
        requestedDate = isoDateOrNull;
        recompute();
    }

    private void recompute() {
        final SessionEntity s = session;
        final List<BranchEntity> b = branches;
        final List<DailyMetricEntity> m = metrics;
        if (s == null || b == null || m == null) {
            return;
        }
        final String date = requestedDate;
        final int mine = sequence.incrementAndGet();
        container.io().execute(() -> {
            List<BranchInfo> infos = new ArrayList<>();
            for (BranchEntity e : b) {
                infos.add(new BranchInfo(e.id, e.name));
            }
            List<MetricRow> rows = new ArrayList<>(m.size());
            for (DailyMetricEntity e : m) {
                rows.add(new MetricRow(e.branchId, e.date, e.sales, e.profit, e.expenses, e.cash, e.bank, e.mobile,
                        e.stock, e.customerDebt, e.supplierDebt));
            }
            DashboardModel built = DashboardBuilder.build(s.allowedWidgets, s.permDashboard, infos, rows,
                    s.selectedBranchId, date);
            if (sequence.get() == mine) {      // drop results that a newer change has already replaced
                model.postValue(built);
            }
        });
    }
}
