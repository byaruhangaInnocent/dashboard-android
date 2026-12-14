package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

/** What the inventory of one branch is "as of", plus the headline stock value the server reported. */
@Entity(
        tableName = "inventory_meta",
        primaryKeys = {"branchId"},
        indices = {@Index("tenantId")})
public class InventoryMetaEntity {
    @NonNull public String branchId = "";
    @NonNull public String tenantId = "";

    /** ISO date of the snapshot the inventory comes from. */
    @Nullable public String asOf;
    /** Dead-stock threshold (days) the desktop used; 0 when unknown. */
    public int thresholdDays;
    @Nullable public Long stockValue;
    public long serverRevision;
}
