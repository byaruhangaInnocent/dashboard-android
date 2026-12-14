package com.ebos.dashboard.inventory;

/** A product the desktop app reported as dead stock. */
public final class DeadRow {
    public final String branchId, key, name;
    public final Long daysSinceLastSale, stockValue;
    public final boolean neverSold;

    public DeadRow(String branchId, String key, String name, Long daysSinceLastSale, Long stockValue, boolean neverSold) {
        this.branchId = branchId;
        this.key = key;
        this.name = name == null ? "" : name;
        this.daysSinceLastSale = daysSinceLastSale;
        this.stockValue = stockValue;
        this.neverSold = neverSold;
    }
}
