package com.ebos.dashboard.data.db.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A local business change waiting to reach the server. Written in the same transaction as the
 * local change itself, and only closed by a server verdict.
 */
@Entity(
        tableName = "outbox_event",
        indices = {
                @Index(value = {"operationId"}, unique = true),
                @Index(value = {"tenantId", "status", "nextAttemptAtMs"}),
                @Index(value = {"tenantId", "entity", "entityId"})})
public class OutboxEventEntity {

    /** Strictly increasing: defines send order. */
    @PrimaryKey(autoGenerate = true)
    public long seq;

    /** Idempotency key, a random UUID. Reused on every retry. */
    @NonNull public String operationId = "";
    @NonNull public String tenantId = "";
    @NonNull public String entity = "";
    @NonNull public String entityId = "";
    @NonNull public String op = "";
    /** Server revision the change was based on; -1 for creates. */
    public long baseRevision = -1;
    @NonNull public String payloadJson = "{}";

    public long createdAtMs;
    @NonNull public String status = "PENDING";
    public int attemptCount;
    public long nextAttemptAtMs;
    public long lastAttemptAtMs;
    @Nullable public String lastError;
    public long serverRevision = -1;
    public long completedAtMs;
}
