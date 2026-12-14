package com.ebos.dashboard.reports;

import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.dashboard.DashboardModel;
import com.ebos.dashboard.dashboard.MetricRow;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Sales report, profit and loss, and business value, worked out from the figures stored on the phone.
 * The arithmetic is the web reports page's own (SnapshotReportService / ReportController): figures are added
 * across branches, a missing figure counts as 0, business value uses each branch's newest day.
 */
public final class ReportsBuilder {
    private ReportsBuilder() { }

    /** Longest range that still gets a one-bar-per-day chart. */
    public static final int CHART_MAX_DAYS = 62;
    /** The server sends at most this many days to the phone. */
    public static final int MAX_RANGE_DAYS = 366;

    public enum Preset { LAST_7, LAST_30, THIS_MONTH, LAST_MONTH, LAST_90 }

    public static final class Range {
        public final LocalDate from;
        public final LocalDate to;

        public Range(LocalDate from, LocalDate to) {
            this.from = from;
            this.to = to;
        }
    }

    /** "Last N days" means N calendar days ending today (today included). */
    public static Range presetRange(Preset p, LocalDate today) {
        switch (p) {
            case LAST_7: return new Range(today.minusDays(6), today);
            case LAST_30: return new Range(today.minusDays(29), today);
            case LAST_90: return new Range(today.minusDays(89), today);
            case THIS_MONTH: return new Range(today.withDayOfMonth(1), today);
            default: {
                LocalDate first = today.withDayOfMonth(1).minusMonths(1);
                return new Range(first, first.withDayOfMonth(first.lengthOfMonth()));
            }
        }
    }

    public static ReportsModel build(boolean permReports, List<BranchInfo> branches, List<MetricRow> rows,
                                     String selectedBranchId, LocalDate fromIn, LocalDate toIn) {
        LocalDate from = fromIn.isAfter(toIn) ? toIn : fromIn;
        LocalDate to = fromIn.isAfter(toIn) ? fromIn : toIn;
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_RANGE_DAYS) {
            from = to.minusDays(MAX_RANGE_DAYS - 1);
        }
        int rangeDays = (int) (ChronoUnit.DAYS.between(from, to) + 1);
        List<ReportsModel.Day> noDays = Collections.emptyList();
        if (!permReports) {
            return new ReportsModel(true, false, branches, null, from.toString(), to.toString(), rangeDays, noDays,
                    0, 0, 0, false, Collections.<DashboardModel.Bar>emptyList(), null, 0);
        }
        Set<String> all = new HashSet<>();
        for (BranchInfo b : branches) {
            all.add(b.id);
        }
        String selected = selectedBranchId != null && all.contains(selectedBranchId) ? selectedBranchId : null;
        Set<String> included = selected == null ? all : Collections.singleton(selected);

        List<MetricRow> scoped = new ArrayList<>();
        for (MetricRow r : rows) {
            if (included.contains(r.branchId)) {
                scoped.add(r);
            }
        }
        if (scoped.isEmpty()) {
            return new ReportsModel(false, true, branches, selected, from.toString(), to.toString(), rangeDays, noDays,
                    0, 0, 0, false, Collections.<DashboardModel.Bar>emptyList(), null, included.size());
        }

        // Daily totals across branches, inside the range (both ends included).
        String fromIso = from.toString();
        String toIso = to.toString();
        Map<String, long[]> perDay = new TreeMap<>();
        for (MetricRow r : scoped) {
            if (r.date.compareTo(fromIso) >= 0 && r.date.compareTo(toIso) <= 0) {
                long[] v = perDay.get(r.date);
                if (v == null) {
                    v = new long[3];
                    perDay.put(r.date, v);
                }
                v[0] += nz(r.sales);
                v[1] += nz(r.profit);
                v[2] += nz(r.expenses);
            }
        }
        List<ReportsModel.Day> days = new ArrayList<>();
        long totalSales = 0, totalProfit = 0, totalExpenses = 0;
        for (Map.Entry<String, long[]> e : perDay.entrySet()) {
            long[] v = e.getValue();
            days.add(new ReportsModel.Day(e.getKey(), v[0], v[1], v[2]));
            totalSales += v[0];
            totalProfit += v[1];
            totalExpenses += v[2];
        }

        boolean chart = rangeDays <= CHART_MAX_DAYS;
        List<DashboardModel.Bar> bars = new ArrayList<>();
        if (chart) {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                long[] v = perDay.get(d.toString());
                bars.add(new DashboardModel.Bar(d.toString(), String.valueOf(d.getDayOfMonth()),
                        v == null ? null : Long.valueOf(v[0]), false));
            }
        }

        return new ReportsModel(false, false, branches, selected, fromIso, toIso, rangeDays, days,
                totalSales, totalProfit, totalExpenses, chart, bars, businessValue(scoped), included.size());
    }

    /** Each branch's newest day (whatever the report range), figures added across branches. */
    private static ReportsModel.BusinessValue businessValue(List<MetricRow> scoped) {
        Map<String, MetricRow> latest = new HashMap<>();
        for (MetricRow r : scoped) {
            MetricRow cur = latest.get(r.branchId);
            if (cur == null || r.date.compareTo(cur.date) > 0) {
                latest.put(r.branchId, r);
            }
        }
        long stock = 0, cash = 0, bank = 0, mobile = 0, customerDebt = 0, supplierDebt = 0;
        String asOf = null;
        for (MetricRow r : latest.values()) {
            stock += nz(r.stock);
            cash += nz(r.cash);
            bank += nz(r.bank);
            mobile += nz(r.mobile);
            customerDebt += nz(r.customerDebt);
            supplierDebt += nz(r.supplierDebt);
            if (asOf == null || r.date.compareTo(asOf) < 0) {
                asOf = r.date;
            }
        }
        return new ReportsModel.BusinessValue(stock, cash, bank, mobile, customerDebt, supplierDebt, asOf, latest.size());
    }

    private static long nz(Long v) {
        return v == null ? 0 : v;
    }
}
