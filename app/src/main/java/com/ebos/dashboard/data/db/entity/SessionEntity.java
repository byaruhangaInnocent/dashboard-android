package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * The signed-in user. Exactly one row (id = 1). Tokens are NOT stored here; they live in
 * {@code SecureTokenStore}. Permissions are a snapshot from the server used only to decide what
 * to show; the server re-checks every request.
 */
@Entity(tableName = "session")
public class SessionEntity {

    public static final int SINGLETON_ID = 1;

    @PrimaryKey
    public int id = SINGLETON_ID;

    @NonNull public String userId = "";
    @NonNull public String tenantId = "";
    @Nullable public String email;
    @Nullable public String displayName;
    @Nullable public String role;
    @Nullable public String tenantName;

    public boolean dashboardEnabled = true;
    public boolean permDashboard;
    public boolean permCashBank;
    public boolean permInventory;
    public boolean permSalesHistory;
    public boolean permReports;
    public boolean permSubscriptions;

    /** Comma-separated allowed dashboard items; null = unrestricted (owner, admin, unrestricted staff). */
    @Nullable public String allowedWidgets;

    /** ACTIVE, GRACE, EXPIRED, REVOKED, UNLICENSED... as reported by the server. Informational. */
    @Nullable public String entitlementState;

    @Nullable public String selectedBranchId;

    public long signedInAtMs;
    /** Last time any request to the server succeeded. Drives the offline-too-long rule. */
    public long lastServerContactMs;
}
