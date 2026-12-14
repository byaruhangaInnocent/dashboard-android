package com.ebos.dashboard.inventory;

import com.ebos.dashboard.dashboard.BranchInfo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns locally stored inventory into what the inventory screen shows. No network, no Android.
 * Availability rules are the server's own (InventoryInsightService): a product with no quantity is not
 * counted; quantity at or below zero is "out"; at or below its reorder level is "low".
 */
public final class InventoryBuilder {
    private InventoryBuilder() { }

    public static final int DEFAULT_DEAD_STOCK_DAYS = 90;

    public static InventoryModel build(boolean permInventory, List<BranchInfo> branches, List<InvRow> items,
                                       List<DeadRow> dead, List<InvMeta> metas, String selectedBranchId,
                                       InventoryModel.Filter filter, String query) {
        InventoryModel.Filter f = filter == null ? InventoryModel.Filter.ALL : filter;
        String q = query == null ? "" : query.trim();
        if (!permInventory) {
            return new InventoryModel(true, false, branches, null, null, null, 0, 0, 0, 0, 0, null, null, 0,
                    false, f, q, Collections.<InventoryModel.ProductLine>emptyList(),
                    Collections.<InventoryModel.DeadLine>emptyList());
        }
        Map<String, String> branchNames = new HashMap<>();
        for (BranchInfo b : branches) {
            branchNames.put(b.id, b.name);
        }
        String selected = selectedBranchId != null && branchNames.containsKey(selectedBranchId) ? selectedBranchId : null;
        Set<String> included = selected == null ? branchNames.keySet() : Collections.singleton(selected);

        List<InvRow> scoped = new ArrayList<>();
        for (InvRow r : items) {
            if (included.contains(r.branchId)) {
                scoped.add(r);
            }
        }
        List<DeadRow> scopedDead = new ArrayList<>();
        for (DeadRow d : dead) {
            if (included.contains(d.branchId)) {
                scopedDead.add(d);
            }
        }
        String asOf = null;
        long stockSum = 0;
        boolean anyStock = false;
        int threshold = 0;
        boolean anyMeta = false;
        for (InvMeta m : metas) {
            if (!included.contains(m.branchId)) {
                continue;
            }
            anyMeta = true;
            if (m.asOf != null && (asOf == null || m.asOf.compareTo(asOf) < 0)) {
                asOf = m.asOf;
            }
            if (m.stockValue != null) {
                stockSum += m.stockValue;
                anyStock = true;
            }
            threshold = Math.max(threshold, m.thresholdDays);
        }
        boolean showNames = included.size() > 1;
        if (!anyMeta && scoped.isEmpty() && scopedDead.isEmpty()) {
            return new InventoryModel(false, true, branches, selected, null, null, 0, 0, 0, 0, 0, null, null,
                    DEFAULT_DEAD_STOCK_DAYS, showNames, f, q, Collections.<InventoryModel.ProductLine>emptyList(),
                    Collections.<InventoryModel.DeadLine>emptyList());
        }

        int inStock = 0, low = 0, out = 0;
        for (InvRow r : scoped) {
            switch (status(r)) {
                case OUT: out++; break;
                case LOW: low++; break;
                default:
                    if (r.quantity != null) {
                        inStock++;
                    }
            }
        }
        long deadSum = 0;
        for (DeadRow d : scopedDead) {
            deadSum += d.stockValue == null ? 0 : d.stockValue;
        }
        Long stockValue = anyStock ? stockSum : null;
        BigDecimal share = null;
        if (stockValue != null && stockValue > 0) {
            share = BigDecimal.valueOf(deadSum).multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(stockValue), 1, RoundingMode.HALF_UP);
        }

        List<InventoryModel.ProductLine> lines = new ArrayList<>();
        List<InventoryModel.DeadLine> deadLines = new ArrayList<>();
        if (f == InventoryModel.Filter.DEAD) {
            for (DeadRow d : scopedDead) {
                if (matches(q, d.name, null, null)) {
                    deadLines.add(new InventoryModel.DeadLine(d, branchNames.get(d.branchId)));
                }
            }
            Collections.sort(deadLines, new Comparator<InventoryModel.DeadLine>() {
                @Override
                public int compare(InventoryModel.DeadLine a, InventoryModel.DeadLine b) {
                    long va = a.row.stockValue == null ? 0 : a.row.stockValue;
                    long vb = b.row.stockValue == null ? 0 : b.row.stockValue;
                    int c = Long.compare(vb, va);
                    return c != 0 ? c : a.row.name.compareToIgnoreCase(b.row.name);
                }
            });
        } else {
            for (InvRow r : scoped) {
                InventoryModel.Status st = status(r);
                boolean keep = f == InventoryModel.Filter.ALL
                        || (f == InventoryModel.Filter.LOW && st != InventoryModel.Status.OK)
                        || (f == InventoryModel.Filter.OUT && st == InventoryModel.Status.OUT);
                if (keep && matches(q, r.name, r.code, r.category)) {
                    lines.add(new InventoryModel.ProductLine(r, branchNames.get(r.branchId), st));
                }
            }
            Collections.sort(lines, comparatorFor(f));
        }
        return new InventoryModel(false, false, branches, selected, asOf, stockValue, scoped.size(), inStock, low, out,
                scopedDead.size(), deadSum, share, threshold > 0 ? threshold : DEFAULT_DEAD_STOCK_DAYS,
                showNames, f, q, lines, deadLines);
    }

    /** Same rules as the server: no quantity = not counted; <= 0 out; <= reorder level low. */
    public static InventoryModel.Status status(InvRow r) {
        if (r.quantity == null) {
            return InventoryModel.Status.OK;
        }
        if (r.quantity.signum() <= 0) {
            return InventoryModel.Status.OUT;
        }
        if (r.reorderLevel != null && r.quantity.compareTo(r.reorderLevel) <= 0) {
            return InventoryModel.Status.LOW;
        }
        return InventoryModel.Status.OK;
    }

    private static Comparator<InventoryModel.ProductLine> comparatorFor(final InventoryModel.Filter f) {
        return new Comparator<InventoryModel.ProductLine>() {
            @Override
            public int compare(InventoryModel.ProductLine a, InventoryModel.ProductLine b) {
                if (f == InventoryModel.Filter.LOW) {
                    // Most urgent first: out of stock, then lowest quantity relative to the reorder level.
                    int c = Double.compare(urgency(a.row), urgency(b.row));
                    if (c != 0) {
                        return c;
                    }
                } else if (f == InventoryModel.Filter.ALL) {
                    boolean aa = a.status != InventoryModel.Status.OK;
                    boolean bb = b.status != InventoryModel.Status.OK;
                    if (aa != bb) {
                        return aa ? -1 : 1;           // low or out first, like the web page
                    }
                }
                int n = a.row.name.compareToIgnoreCase(b.row.name);
                if (n != 0) {
                    return n;
                }
                String an = a.branchName == null ? "" : a.branchName;
                String bn = b.branchName == null ? "" : b.branchName;
                return an.compareToIgnoreCase(bn);
            }
        };
    }

    private static double urgency(InvRow r) {
        if (r.quantity == null || r.quantity.signum() <= 0) {
            return -1;
        }
        if (r.reorderLevel == null || r.reorderLevel.signum() <= 0) {
            return 1;
        }
        return r.quantity.doubleValue() / r.reorderLevel.doubleValue();
    }

    private static boolean matches(String q, String a, String b, String c) {
        if (q.isEmpty()) {
            return true;
        }
        String needle = q.toLowerCase(Locale.ROOT);
        return contains(a, needle) || contains(b, needle) || contains(c, needle);
    }

    private static boolean contains(String hay, String needle) {
        return hay != null && hay.toLowerCase(Locale.ROOT).contains(needle);
    }
}
