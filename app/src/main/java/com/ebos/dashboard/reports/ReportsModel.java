package com.ebos.dashboard.reports;

import com.ebos.dashboard.dashboard.BranchInfo;
import com.ebos.dashboard.dashboard.DashboardModel;

import java.util.List;

/** Everything the reports screen shows, already decided. Money in minor units; a missing figure counts as 0, as on the web. */
public final class ReportsModel {

    public static final class Day {
        public final String date;
        public final long sales, profit, expenses;

        public Day(String date, long sales, long profit, long expenses) {
            this.date = date;
            this.sales = sales;
            this.profit = profit;
            this.expenses = expenses;
        }
    }

    public static final class BusinessValue {
        public final long stock, cash, bank, mobile, customerDebt, supplierDebt;
        public final long totalAssets, totalLiabilities, netValue;
        /** Oldest "latest day" among the branches counted: the figures are no fresher than that. */
        public final String asOf;
        public final int branchesCounted;

        public BusinessValue(long stock, long cash, long bank, long mobile, long customerDebt, long supplierDebt,
                             String asOf, int branchesCounted) {
            this.stock = stock;
            this.cash = cash;
            this.bank = bank;
            this.mobile = mobile;
            this.customerDebt = customerDebt;
            this.supplierDebt = supplierDebt;
            // Same formula as the server: assets minus supplier debts (loans are not tracked).
            this.totalAssets = stock + cash + bank + mobile + customerDebt;
            this.totalLiabilities = supplierDebt;
            this.netValue = totalAssets - totalLiabilities;
            this.asOf = asOf;
            this.branchesCounted = branchesCounted;
        }
    }

    public final boolean noAccess;
    /** Allowed, but nothing has been synced yet. */
    public final boolean empty;
    public final List<BranchInfo> branches;
    /** Null = all branches. */
    public final String selectedBranchId;
    public final String from;
    public final String to;
    public final int rangeDays;
    /** One entry per date that has figures, oldest first (like the web table). */
    public final List<Day> days;
    public final long totalSales, totalProfit, totalExpenses;
    // Profit and loss, same arithmetic as the web page.
    public final long revenue, costOfGoods, grossProfit, netProfit;
    /** One bar per calendar day of the range; only for ranges of up to {@link ReportsBuilder#CHART_MAX_DAYS} days. */
    public final boolean chartAvailable;
    public final List<DashboardModel.Bar> bars;
    /** Null when no figures exist for the branches shown. */
    public final BusinessValue businessValue;
    public final int branchesTotal;

    public ReportsModel(boolean noAccess, boolean empty, List<BranchInfo> branches, String selectedBranchId,
                        String from, String to, int rangeDays, List<Day> days,
                        long totalSales, long totalProfit, long totalExpenses,
                        boolean chartAvailable, List<DashboardModel.Bar> bars,
                        BusinessValue businessValue, int branchesTotal) {
        this.noAccess = noAccess;
        this.empty = empty;
        this.branches = branches;
        this.selectedBranchId = selectedBranchId;
        this.from = from;
        this.to = to;
        this.rangeDays = rangeDays;
        this.days = days;
        this.totalSales = totalSales;
        this.totalProfit = totalProfit;
        this.totalExpenses = totalExpenses;
        this.revenue = totalSales;
        this.costOfGoods = totalSales - totalProfit;      // "Cost of goods sold (est.)": revenue minus profit
        this.grossProfit = totalProfit;
        this.netProfit = totalProfit - totalExpenses;     // net profit = profit minus expenses
        this.chartAvailable = chartAvailable;
        this.bars = bars;
        this.businessValue = businessValue;
        this.branchesTotal = branchesTotal;
    }
}
