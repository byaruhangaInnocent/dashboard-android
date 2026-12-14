package com.ebos.dashboard.inventory;

import java.math.BigDecimal;

/** One product of one branch. Money in minor units; any figure may be null (not sent). */
public final class InvRow {
    public final String branchId, key, code, name, category;
    public final BigDecimal quantity, reorderLevel;
    public final Long cost, minPrice, price, stockValue;

    public InvRow(String branchId, String key, String code, String name, String category,
                  BigDecimal quantity, BigDecimal reorderLevel, Long cost, Long minPrice, Long price, Long stockValue) {
        this.branchId = branchId;
        this.key = key;
        this.code = code;
        this.name = name == null ? "" : name;
        this.category = category;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
        this.cost = cost;
        this.minPrice = minPrice;
        this.price = price;
        this.stockValue = stockValue;
    }
}
