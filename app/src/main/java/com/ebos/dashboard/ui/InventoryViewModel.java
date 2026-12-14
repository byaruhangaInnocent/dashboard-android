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
import com.ebos.dashboard.data.db.entity.BranchEntity;
import com.ebos.dashboard.data.db.entity.DeadStockEntity;
import com.ebos.dashboard.data.db.entity.InventoryItemEntity;
import com.ebos.dashboard.data.db.entity.InventoryMetaEntity;
import com.ebos.dashboard.data.db.entity.SessionEntity;
import com.ebos.dashboard.inventory.DeadRow;
import com.ebos.dashboard.inventory.InvMeta;
import com.ebos.dashboard.inventory.InvRow;
import com.ebos.dashboard.inventory.InventoryBuilder;
import com.ebos.dashboard.inventory.InventoryModel;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Feeds the inventory screen from the LOCAL database only, so it opens instantly and works offline. */
public class InventoryViewModel extends AndroidViewModel {

    private final AppContainer container;
    private final MediatorLiveData<InventoryModel> model = new MediatorLiveData<>();
    private final AtomicInteger sequence = new AtomicInteger();

    private SessionEntity session;
    private List<BranchEntity> branches;
    private List<InventoryItemEntity> items;
    private List<DeadStockEntity> dead;
    private List<InventoryMetaEntity> metas;
    private InventoryModel.Filter filter = InventoryModel.Filter.ALL;
    private String query = "";

    public InventoryViewModel(@NonNull Application application) {
        super(application);
        container = ((EbosApp) application).container();

        LiveData<SessionEntity> sessionLd = container.db().sessionDao().observe();
        LiveData<List<BranchEntity>> branchLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().branchDao().observeForTenant(s.tenantId));
        LiveData<List<InventoryItemEntity>> itemLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().inventoryDao().observeItems(s.tenantId));
        LiveData<List<DeadStockEntity>> deadLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().inventoryDao().observeDead(s.tenantId));
        LiveData<List<InventoryMetaEntity>> metaLd = Transformations.switchMap(sessionLd,
                s -> s == null ? null : container.db().inventoryDao().observeMeta(s.tenantId));

        model.addSource(sessionLd, v -> { session = v; recompute(); });
        model.addSource(branchLd, v -> { branches = v; recompute(); });
        model.addSource(itemLd, v -> { items = v; recompute(); });
        model.addSource(deadLd, v -> { dead = v; recompute(); });
        model.addSource(metaLd, v -> { metas = v; recompute(); });
    }

    public LiveData<InventoryModel> model() {
        return model;
    }

    public void selectBranch(String branchIdOrNull) {
        container.io().execute(() -> container.db().sessionDao().selectBranch(branchIdOrNull));
    }

    /** Main thread only. */
    public void setFilter(InventoryModel.Filter f) {
        if (f == filter) {
            return;
        }
        filter = f;
        recompute();
    }

    /** Main thread only. */
    public void setQuery(String q) {
        String next = q == null ? "" : q;
        if (next.equals(query)) {
            return;
        }
        query = next;
        recompute();
    }

    private void recompute() {
        final SessionEntity s = session;
        final List<BranchEntity> b = branches;
        final List<InventoryItemEntity> i = items;
        final List<DeadStockEntity> d = dead;
        final List<InventoryMetaEntity> m = metas;
        if (s == null || b == null || i == null || d == null || m == null) {
            return;
        }
        final InventoryModel.Filter f = filter;
        final String q = query;
        final int mine = sequence.incrementAndGet();
        container.io().execute(() -> {
            List<BranchInfo> infos = new ArrayList<>();
            for (BranchEntity e : b) {
                infos.add(new BranchInfo(e.id, e.name));
            }
            List<InvRow> rows = new ArrayList<>(i.size());
            for (InventoryItemEntity e : i) {
                rows.add(new InvRow(e.branchId, e.itemKey, e.code, e.name, e.category,
                        decimal(e.quantity), decimal(e.reorderLevel), e.cost, e.minPrice, e.price, e.stockValue));
            }
            List<DeadRow> deadRows = new ArrayList<>(d.size());
            for (DeadStockEntity e : d) {
                deadRows.add(new DeadRow(e.branchId, e.itemKey, e.name, e.daysSinceLastSale, e.stockValue, e.neverSold));
            }
            List<InvMeta> metaRows = new ArrayList<>(m.size());
            for (InventoryMetaEntity e : m) {
                metaRows.add(new InvMeta(e.branchId, e.asOf, e.thresholdDays, e.stockValue));
            }
            InventoryModel built = InventoryBuilder.build(s.permInventory, infos, rows, deadRows, metaRows,
                    s.selectedBranchId, f, q);
            if (sequence.get() == mine) {      // drop results that a newer change has already replaced
                model.postValue(built);
            }
        });
    }

    private static BigDecimal decimal(String s) {
        if (s == null) {
            return null;
        }
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
