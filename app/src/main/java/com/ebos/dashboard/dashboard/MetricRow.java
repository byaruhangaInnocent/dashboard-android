package com.ebos.dashboard.dashboard;

/** One branch-day of server figures, in minor units. A null figure was not sent; it is never zero. */
public final class MetricRow {
    public final String branchId;
    /** ISO yyyy-MM-dd. */
    public final String date;
    public final Long sales, profit, expenses, cash, bank, mobile, stock, customerDebt, supplierDebt;

    /** Without expenses (the dashboard does not use them). */
    public MetricRow(String branchId, String date, Long sales, Long profit, Long cash, Long bank,
                     Long mobile, Long stock, Long customerDebt, Long supplierDebt) {
        this(branchId, date, sales, profit, null, cash, bank, mobile, stock, customerDebt, supplierDebt);
    }

    public MetricRow(String branchId, String date, Long sales, Long profit, Long expenses, Long cash, Long bank,
                     Long mobile, Long stock, Long customerDebt, Long supplierDebt) {
        this.branchId = branchId;
        this.date = date;
        this.sales = sales;
        this.profit = profit;
        this.expenses = expenses;
        this.cash = cash;
        this.bank = bank;
        this.mobile = mobile;
        this.stock = stock;
        this.customerDebt = customerDebt;
        this.supplierDebt = supplierDebt;
    }
}
