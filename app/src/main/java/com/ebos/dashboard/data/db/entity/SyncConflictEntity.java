package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A change the server refused because the record had moved on. Kept until a person resolves it. */
@Entity(tableName = "sync_conflict", indices = {@Index("tenantId"), @Index(value = {"operationId"}, unique = true)})
public class SyncConflictEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull public String tenantId = "";
    @NonNull public String operationId = "";
    @NonNull public String entity = "";
    @NonNull public String entityId = "";
    @NonNull public String localPayloadJson = "{}";
    @Nullable public String serverPayloadJson;
    public long serverRevision = -1;
    public long detectedAtMs;
    /** SERVER_WINS or MANUAL_REVIEW (the policy in force when it was detected). */
    @NonNull public String strategy = "MANUAL_REVIEW";
    /** UNRESOLVED, ACCEPTED_SERVER, REAPPLIED, DISCARDED. */
    @NonNull public String resolution = "UNRESOLVED";
    public long resolvedAtMs;
}
