package com.ebos.dashboard.inventory;

/** What one branch's inventory is as of, and the headline stock value the server reported for it. */
public final class InvMeta {
    public final String branchId, asOf;
    public final int thresholdDays;
    public final Long stockValue;

    public InvMeta(String branchId, String asOf, int thresholdDays, Long stockValue) {
        this.branchId = branchId;
        this.asOf = asOf;
        this.thresholdDays = thresholdDays;
        this.stockValue = stockValue;
    }
}
