package com.ebos.dashboard.data.sync;

import com.ebos.dashboard.data.db.dao.InventoryDao;
import com.ebos.dashboard.data.db.entity.DeadStockEntity;
import com.ebos.dashboard.data.db.entity.InventoryItemEntity;
import com.ebos.dashboard.data.db.entity.InventoryMetaEntity;
import com.ebos.dashboard.sync.PullPage;
import com.ebos.dashboard.util.Money;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores one branch's latest inventory. The change id is the branch id; every change replaces that branch's
 * products and dead-stock list as a whole (so a product that disappeared on the server disappears here).
 * Payload: asOf, thresholdDays, stockValue, products[{key,code,name,category,qty,reorder,cost,minPrice,price,value}],
 * dead[{key,name,days,value,never}]. One unreadable number is stored as "not sent"; it never fails the page.
 */
public final class InventoryBranchApplier implements ChangeApplier {

    public static final String ENTITY = "inventory_branch";

    private final InventoryDao dao;

    public InventoryBranchApplier(InventoryDao dao) {
        this.dao = dao;
    }

    @Override
    public String entity() {
        return ENTITY;
    }

    @Override
    public void apply(String tenantId, PullPage.Change change) {
        String branchId = change.id;
        if (branchId == null || branchId.isEmpty()) {
            throw new IllegalArgumentException("Bad inventory_branch id");
        }
        clearBranch(tenantId, branchId);
        if (change.isDelete()) {
            return;
        }
        JsonObject p = JsonParser.parseString(change.payloadJson).getAsJsonObject();

        List<InventoryItemEntity> items = new ArrayList<>();
        JsonArray products = array(p, "products");
        for (JsonElement el : products) {
            JsonObject o = el.getAsJsonObject();
            String key = text(o, "key");
            if (key == null) {
                continue;
            }
            InventoryItemEntity e = new InventoryItemEntity();
            e.tenantId = tenantId;            // from the engine's scope, never from the payload
            e.branchId = branchId;
            e.itemKey = key;
            e.code = text(o, "code");
            String name = text(o, "name");
            e.name = name == null ? "" : name;
            e.category = text(o, "category");
            e.quantity = decimal(o, "qty");
            e.reorderLevel = decimal(o, "reorder");
            e.cost = money(o, "cost");
            e.minPrice = money(o, "minPrice");
            e.price = money(o, "price");
            e.stockValue = money(o, "value");
            items.add(e);
        }

        List<DeadStockEntity> dead = new ArrayList<>();
        for (JsonElement el : array(p, "dead")) {
            JsonObject o = el.getAsJsonObject();
            String key = text(o, "key");
            if (key == null) {
                continue;
            }
            DeadStockEntity d = new DeadStockEntity();
            d.tenantId = tenantId;
            d.branchId = branchId;
            d.itemKey = key;
            String name = text(o, "name");
            d.name = name == null ? "" : name;
            d.daysSinceLastSale = integer(o, "days");
            d.stockValue = money(o, "value");
            JsonElement never = o.get("never");
            d.neverSold = never != null && !never.isJsonNull() && never.getAsBoolean();
            dead.add(d);
        }

        InventoryMetaEntity meta = new InventoryMetaEntity();
        meta.tenantId = tenantId;
        meta.branchId = branchId;
        meta.asOf = text(p, "asOf");
        Long threshold = integer(p, "thresholdDays");
        meta.thresholdDays = threshold == null ? 0 : (int) Math.max(0, Math.min(threshold, 100000));
        meta.stockValue = money(p, "stockValue");
        meta.serverRevision = change.revision;

        dao.upsertItems(items);
        dao.upsertDead(dead);
        dao.upsertMeta(meta);
    }

    @Override
    public void clearTenant(String tenantId) {
        dao.deleteItemsForTenant(tenantId);
        dao.deleteDeadForTenant(tenantId);
        dao.deleteMetaForTenant(tenantId);
    }

    @Override
    public void clearBranch(String tenantId, String branchId) {
        dao.deleteItemsForBranch(tenantId, branchId);
        dao.deleteDeadForBranch(tenantId, branchId);
        dao.deleteMetaForBranch(tenantId, branchId);
    }

    // ------------------------------------------------------------------ JSON helpers (lenient)

    private static JsonArray array(JsonObject o, String key) {
        JsonElement v = o.get(key);
        return v != null && v.isJsonArray() ? v.getAsJsonArray() : new JsonArray();
    }

    private static String text(JsonObject o, String key) {
        JsonElement v = o.get(key);
        return v == null || v.isJsonNull() ? null : v.getAsString();
    }

    private static String decimal(JsonObject o, String key) {
        String s = text(o, key);
        if (s == null) {
            return null;
        }
        try {
            return new BigDecimal(s).toPlainString();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long money(JsonObject o, String key) {
        String s = text(o, key);
        if (s == null) {
            return null;
        }
        try {
            return Money.toMinor(new BigDecimal(s));
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    private static Long integer(JsonObject o, String key) {
        String s = text(o, key);
        if (s == null) {
            return null;
        }
        try {
            return new BigDecimal(s).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }
}
