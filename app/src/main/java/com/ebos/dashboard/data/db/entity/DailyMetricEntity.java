package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

/**
 * Server-calculated figures for one branch on one day (one row of the server's daily snapshot).
 * Money is stored as whole minor units (amount x 100) so it sorts and sums exactly.
 * A null figure means the server did not send it (not permitted for this user, or not reported);
 * it is never shown as zero.
 */
@Entity(
        tableName = "daily_metric",
        primaryKeys = {"branchId", "date"},
        indices = {@Index("tenantId"), @Index(value = {"tenantId", "date"})})
public class DailyMetricEntity {
    @NonNull public String branchId = "";
    /** ISO yyyy-MM-dd. */
    @NonNull public String date = "";
    @NonNull public String tenantId = "";

    @Nullable public Long sales;
    @Nullable public Long profit;
    @Nullable public Long realizedProfit;
    @Nullable public Long expenses;
    @Nullable public Long collected;
    @Nullable public Long outstanding;
    @Nullable public Long cash;
    @Nullable public Long bank;
    @Nullable public Long mobile;
    @Nullable public Long stock;
    @Nullable public Long customerDebt;
    @Nullable public Long supplierDebt;

    public long serverRevision;
}
