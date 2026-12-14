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
import com.ebos.dashboard.dashboard.MetricRow;
import com.ebos.dashboard.data.db.entity.BranchEntity;
import com.ebos.dashboard.data.db.entity.DailyMetricEntity;
import com.ebos.dashboard.data.db.entity.SessionEntity;
import com.ebos.dashboard.reports.ReportsBuilder;
import com.ebos.dashboard.reports.ReportsModel;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Feeds the reports screen from the LOCAL database only: it opens instantly and works offline. */
public class ReportsViewModel extends AndroidViewModel {

    public enum Mode { SALES, PROFIT_LOSS, BUSINESS_VALUE }

    private final AppContainer container;
    private final MediatorLiveData<ReportsModel> model = new MediatorLiveData<>();
    private final AtomicInteger sequence = new AtomicInteger();

    private SessionEntity session;
    private List<BranchEntity> branches;
    private List<DailyMetricEntity> metrics;

    private Mode mode = Mode.SALES;
    /** Null = a custom range. */
    private ReportsBuilder.Preset preset = ReportsBuilder.Preset.LAST_30;
    private LocalDate from;
    private LocalDate to;

    public ReportsViewModel(@NonNull Application application) {
        super(application);
        container = ((EbosApp) application).container();
        applyPreset(ReportsBuilder.Preset.LAST_30);

        LiveData<SessionEntity> sessionLd = container.db().sessionDao().observe();
        LiveData<List<BranchEntity>> branchLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().branchDao().observeForTenant(s.tenantId));
        LiveData<List<DailyMetricEntity>> metricLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().dailyMetricDao().observeForTenant(s.tenantId));

        model.addSource(sessionLd, v -> { session = v; recompute(); });
        model.addSource(branchLd, v -> { branches = v; recompute(); });
        model.addSource(metricLd, v -> { metrics = v; recompute(); });
    }

    public LiveData<ReportsModel> model() {
        return model;
    }

    public Mode mode() {
        return mode;
    }

    /** Null when a custom range is active. */
    public ReportsBuilder.Preset preset() {
        return preset;
    }

    public void selectBranch(String branchIdOrNull) {
        container.io().execute(() -> container.db().sessionDao().selectBranch(branchIdOrNull));
    }

    /** Main thread only. The mode only changes what is shown; no recalculation is needed. */
    public void setMode(Mode m) {
        mode = m;
    }

    /** Main thread only. */
    public void setPreset(ReportsBuilder.Preset p) {
        if (p == preset) {
            return;
        }
        applyPreset(p);
        recompute();
    }

    /** Main thread only. */
    public void setCustomRange(LocalDate start, LocalDate end) {
        preset = null;
        from = start.isAfter(end) ? end : start;
        to = start.isAfter(end) ? start : end;
        recompute();
    }

    /** Called when the screen comes back: "last 30 days" must mean the last 30 days as of today. */
    public void refreshToday() {
        if (preset != null) {
            LocalDate beforeFrom = from;
            LocalDate beforeTo = to;
            applyPreset(preset);
            if (!from.equals(beforeFrom) || !to.equals(beforeTo)) {
                recompute();
            }
        }
    }

    private void applyPreset(ReportsBuilder.Preset p) {
        preset = p;
        ReportsBuilder.Range r = ReportsBuilder.presetRange(p, LocalDate.now());
        from = r.from;
        to = r.to;
    }

    private void recompute() {
        final SessionEntity s = session;
        final List<BranchEntity> b = branches;
        final List<DailyMetricEntity> m = metrics;
        if (s == null || b == null || m == null) {
            return;
        }
        final LocalDate f = from;
        final LocalDate t = to;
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
            ReportsModel built = ReportsBuilder.build(s.permReports, infos, rows, s.selectedBranchId, f, t);
            if (sequence.get() == mine) {      // drop results that a newer change has already replaced
                model.postValue(built);
            }
        });
    }
}
