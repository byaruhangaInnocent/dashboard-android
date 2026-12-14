package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

/** A product the desktop app reported as dead stock (no recent sale) for one branch. */
@Entity(
        tableName = "dead_stock_item",
        primaryKeys = {"branchId", "itemKey"},
        indices = {@Index("tenantId")})
public class DeadStockEntity {
    @NonNull public String branchId = "";
    @NonNull public String itemKey = "";
    @NonNull public String tenantId = "";

    @NonNull public String name = "";
    @Nullable public Long daysSinceLastSale;
    @Nullable public Long stockValue;
    public boolean neverSold;
}
