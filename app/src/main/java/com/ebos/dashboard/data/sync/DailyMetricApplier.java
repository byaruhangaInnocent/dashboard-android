package com.ebos.dashboard.data.sync;

import com.ebos.dashboard.data.db.dao.DailyMetricDao;
import com.ebos.dashboard.data.db.entity.DailyMetricEntity;
import com.ebos.dashboard.sync.PullPage;
import com.ebos.dashboard.util.Money;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.math.BigDecimal;

/**
 * Stores the server's per-branch daily figures. Change id is "branchId|yyyy-MM-dd".
 * Payload keys: sales, profit, realizedProfit, expenses, collected, outstanding, cash, bank,
 * mobile, stock, customerDebt, supplierDebt (any may be null/absent).
 */
public final class DailyMetricApplier implements ChangeApplier {

    public static final String ENTITY = "daily_metric";

    private final DailyMetricDao dao;

    public DailyMetricApplier(DailyMetricDao dao) {
        this.dao = dao;
    }

    @Override
    public String entity() {
        return ENTITY;
    }

    @Override
    public void apply(String tenantId, PullPage.Change change) {
        String[] parts = change.id.split("\\|");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Bad daily_metric id: " + change.id);
        }
        String branchId = parts[0];
        String date = parts[1];

        if (change.isDelete()) {
            dao.delete(tenantId, branchId, date);
            return;
        }
        JsonObject p = JsonParser.parseString(change.payloadJson).getAsJsonObject();
        DailyMetricEntity e = new DailyMetricEntity();
        e.tenantId = tenantId;            // from the engine's scope, never from the payload
        e.branchId = branchId;
        e.date = date;
        e.sales = money(p, "sales");
        e.profit = money(p, "profit");
        e.realizedProfit = money(p, "realizedProfit");
        e.expenses = money(p, "expenses");
        e.collected = money(p, "collected");
        e.outstanding = money(p, "outstanding");
        e.cash = money(p, "cash");
        e.bank = money(p, "bank");
        e.mobile = money(p, "mobile");
        e.stock = money(p, "stock");
        e.customerDebt = money(p, "customerDebt");
        e.supplierDebt = money(p, "supplierDebt");
        e.serverRevision = change.revision;
        dao.upsert(e);
    }

    @Override
    public void clearTenant(String tenantId) {
        dao.deleteForTenant(tenantId);
    }

    @Override
    public void clearBranch(String tenantId, String branchId) {
        dao.deleteForBranch(tenantId, branchId);
    }

    private static Long money(JsonObject o, String key) {
        JsonElement v = o.get(key);
        if (v == null || v.isJsonNull()) {
            return null;
        }
        return Money.toMinor(new BigDecimal(v.getAsString()));
    }
}
