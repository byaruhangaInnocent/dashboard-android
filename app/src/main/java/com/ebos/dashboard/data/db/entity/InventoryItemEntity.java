package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

/**
 * One product of one branch, as in the branch's latest server snapshot. Money is whole minor units (x100);
 * quantities stay as exact decimal text (a product may be sold by weight). A null figure was not sent.
 */
@Entity(
        tableName = "inventory_item",
        primaryKeys = {"branchId", "itemKey"},
        indices = {@Index("tenantId")})
public class InventoryItemEntity {
    @NonNull public String branchId = "";
    /** Unique within the branch (the product code, or the name when it has none). */
    @NonNull public String itemKey = "";
    @NonNull public String tenantId = "";

    @Nullable public String code;
    @NonNull public String name = "";
    @Nullable public String category;
    @Nullable public String quantity;
    @Nullable public String reorderLevel;
    @Nullable public Long cost;
    @Nullable public Long minPrice;
    @Nullable public Long price;
    @Nullable public Long stockValue;
}
