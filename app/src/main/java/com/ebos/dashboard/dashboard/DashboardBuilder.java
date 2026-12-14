package com.ebos.dashboard.dashboard;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Turns locally stored server figures into what the dashboard shows. No network, no Android.
 * Nothing is recalculated: figures are the server's own, only added together across branches.
 */
public final class DashboardBuilder {
    private DashboardBuilder() { }

    public static final String SALES = "SALES_BILLED";
    public static final String PROFIT = "EXPECTED_PROFIT";
    public static final String CASH = "CASH_BALANCE";
    public static final String BANK = "BANK_BALANCE";
    public static final String MOBILE = "MOBILE_MONEY_BALANCE";
    public static final String STOCK = "STOCK_VALUE";
    public static final String CUSTOMER_DEBT = "CUSTOMER_DEBTS";
    public static final String SUPPLIER_DEBT = "SUPPLIER_DEBTS";

    /** Tile order, same as the web dashboard. */
    public static final String[] TILE_ORDER = {SALES, PROFIT, CASH, BANK, MOBILE, STOCK, CUSTOMER_DEBT, SUPPLIER_DEBT};

    public static final int TREND_DAYS = 14;

    /**
     * @param allowedWidgetsCsv null = unrestricted; otherwise comma-separated allowed item keys ("-" or empty = none)
     */
    public static DashboardModel build(String allowedWidgetsCsv, boolean permDashboard, List<BranchInfo> branches,
                                       List<MetricRow> rows, String selectedBranchId, String requestedDate) {
        if (!permDashboard) {
            return new DashboardModel(true, false, branches, null, null, null, null, 0, 0,
                    Collections.emptyList(), Collections.emptyList());
        }
        Set<String> allBranchIds = new HashSet<>();
        for (BranchInfo b : branches) {
            allBranchIds.add(b.id);
        }
        String selected = selectedBranchId != null && allBranchIds.contains(selectedBranchId) ? selectedBranchId : null;
        Set<String> included = selected == null ? allBranchIds : Collections.singleton(selected);

        List<MetricRow> scoped = new ArrayList<>();
        TreeSet<String> dates = new TreeSet<>();
        for (MetricRow r : rows) {
            if (included.contains(r.branchId)) {
                scoped.add(r);
                dates.add(r.date);
            }
        }
        if (dates.isEmpty()) {
            return new DashboardModel(false, true, branches, selected, null, null, null, 0, included.size(),
                    Collections.emptyList(), Collections.emptyList());
        }

        String date = requestedDate != null && dates.contains(requestedDate) ? requestedDate : dates.last();
        String prev = dates.lower(date);
        String next = dates.higher(date);

        List<MetricRow> onDate = new ArrayList<>();
        Set<String> reporting = new HashSet<>();
        for (MetricRow r : scoped) {
            if (r.date.equals(date)) {
                onDate.add(r);
                reporting.add(r.branchId);
            }
        }

        List<DashboardModel.Tile> tiles = new ArrayList<>();
        for (String key : TILE_ORDER) {
            if (isAllowed(allowedWidgetsCsv, key)) {
                tiles.add(new DashboardModel.Tile(key, sum(onDate, key)));
            }
        }

        List<DashboardModel.Bar> bars = new ArrayList<>();
        if (isAllowed(allowedWidgetsCsv, SALES)) {
            LocalDate end = LocalDate.parse(date);
            for (int i = TREND_DAYS - 1; i >= 0; i--) {
                LocalDate d = end.minusDays(i);
                String iso = d.toString();
                List<MetricRow> dayRows = new ArrayList<>();
                for (MetricRow r : scoped) {
                    if (r.date.equals(iso)) {
                        dayRows.add(r);
                    }
                }
                bars.add(new DashboardModel.Bar(iso, String.valueOf(d.getDayOfMonth()), sum(dayRows, SALES), i == 0));
            }
        }
        return new DashboardModel(false, false, branches, selected, date, prev, next,
                reporting.size(), included.size(), tiles, bars);
    }

    /** Same rule as the web dashboard: null = everything; otherwise only the listed items. */
    public static boolean isAllowed(String allowedWidgetsCsv, String key) {
        if (allowedWidgetsCsv == null) {
            return true;
        }
        for (String token : allowedWidgetsCsv.split(",")) {
            if (token.trim().equals(key)) {
                return true;
            }
        }
        return false;
    }

    /** Sum of a figure over the rows; null when no row has it (so "not sent" is never shown as zero). */
    static Long sum(List<MetricRow> rows, String key) {
        long total = 0;
        boolean any = false;
        for (MetricRow r : rows) {
            Long v = value(r, key);
            if (v != null) {
                total += v;
                any = true;
            }
        }
        return any ? total : null;
    }

    private static Long value(MetricRow r, String key) {
        switch (key) {
            case SALES: return r.sales;
            case PROFIT: return r.profit;
            case CASH: return r.cash;
            case BANK: return r.bank;
            case MOBILE: return r.mobile;
            case STOCK: return r.stock;
            case CUSTOMER_DEBT: return r.customerDebt;
            case SUPPLIER_DEBT: return r.supplierDebt;
            default: return null;
        }
    }
}
