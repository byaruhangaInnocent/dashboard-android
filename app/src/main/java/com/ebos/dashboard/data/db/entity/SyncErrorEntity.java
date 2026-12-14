package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "sync_error", indices = {@Index("tenantId")})
public class SyncErrorEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull public String tenantId = "";
    public long occurredAtMs;
    /** SYNC, PUSH or PULL. */
    @NonNull public String phase = "";
    @NonNull public String code = "";
    @Nullable public String message;
    @Nullable public String operationId;
}
