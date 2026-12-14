package com.ebos.dashboard.network.dto;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class SessionDto {
    @SerializedName("userId") public String userId;
    @SerializedName("email") public String email;
    @SerializedName("displayName") public String displayName;
    @SerializedName("role") public String role;
    @SerializedName("tenantId") public String tenantId;
    @SerializedName("tenantName") public String tenantName;
    @SerializedName("dashboardEnabled") public boolean dashboardEnabled = true;
    @SerializedName("permissions") public Permissions permissions;
    /** null = unrestricted. */
    @SerializedName("widgets") public List<String> widgets;
    @SerializedName("entitlementState") public String entitlementState;

    public static class Permissions {
        @SerializedName("dashboard") public boolean dashboard;
        @SerializedName("cashbank") public boolean cashbank;
        @SerializedName("inventory") public boolean inventory;
        @SerializedName("salesHistory") public boolean salesHistory;
        @SerializedName("reports") public boolean reports;
        @SerializedName("subscriptions") public boolean subscriptions;
    }
}
