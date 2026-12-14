package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Synchronization metadata, one row per business. */
@Entity(tableName = "sync_state")
public class SyncStateEntity {
    @PrimaryKey
    @NonNull
    public String tenantId = "";

    /** Opaque server cursor of the last page that was applied. Null until the first pull succeeds. */
    @Nullable public String cursor;

    public long lastSuccessAtMs;
    public long lastAttemptAtMs;
    /** SyncOutcome name of the last attempt. */
    @Nullable public String lastOutcome;
    @Nullable public String lastMessage;
}
