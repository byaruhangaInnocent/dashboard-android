package com.ebos.dashboard.data.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.ebos.dashboard.data.db.entity.OutboxEventEntity;

import java.util.List;

@Dao
public interface OutboxDao {

    @Insert
    long insert(OutboxEventEntity event);

    /**
     * Due operations, oldest first, skipping any record that still has an earlier operation that is
     * unresolved or waiting, so changes to one record are always delivered in order.
     */
    @Query("SELECT * FROM outbox_event o WHERE o.tenantId = :tenantId AND o.status = 'PENDING' "
            + "AND o.nextAttemptAtMs <= :now "
            + "AND NOT EXISTS (SELECT 1 FROM outbox_event b WHERE b.tenantId = o.tenantId "
            + "  AND b.entity = o.entity AND b.entityId = o.entityId AND b.seq < o.seq "
            + "  AND (b.status IN ('CONFLICT','REJECTED','FAILED','IN_FLIGHT') "
            + "       OR (b.status = 'PENDING' AND b.nextAttemptAtMs > :now))) "
            + "ORDER BY o.seq LIMIT :limit")
    List<OutboxEventEntity> due(String tenantId, long now, int limit);

    @Query("UPDATE outbox_event SET status = 'IN_FLIGHT', attemptCount = attemptCount + 1, "
            + "lastAttemptAtMs = :now WHERE operationId = :operationId")
    void markInFlight(String operationId, long now);

    @Query("SELECT * FROM outbox_event WHERE operationId = :operationId")
    OutboxEventEntity byOperationId(String operationId);

    @Query("UPDATE outbox_event SET status = 'PENDING' WHERE tenantId = :tenantId AND status = 'IN_FLIGHT'")
    int resetInFlight(String tenantId);

    @Query("UPDATE outbox_event SET status = 'PENDING', "
            + "attemptCount = CASE WHEN attemptCount > 0 THEN attemptCount - 1 ELSE 0 END "
            + "WHERE tenantId = :tenantId AND operationId = :operationId AND status = 'IN_FLIGHT'")
    void releaseUnsent(String tenantId, String operationId);

    @Query("UPDATE outbox_event SET status = :status, nextAttemptAtMs = :nextAttemptAtMs, lastError = :error "
            + "WHERE tenantId = :tenantId AND operationId = :operationId")
    void setRetryState(String tenantId, String operationId, String status, long nextAttemptAtMs, String error);

    @Query("UPDATE outbox_event SET status = :status, lastError = :error, serverRevision = :serverRevision, "
            + "completedAtMs = :now WHERE tenantId = :tenantId AND operationId = :operationId")
    void setVerdict(String tenantId, String operationId, String status, String error, long serverRevision, long now);

    @Query("DELETE FROM outbox_event WHERE tenantId = :tenantId AND status = 'DONE' AND completedAtMs < :before")
    int purgeCompleted(String tenantId, long before);

    /** Operations that still need to reach the server (queued, sending, or waiting to retry). */
    @Query("SELECT COUNT(*) FROM outbox_event WHERE tenantId = :tenantId AND status IN ('PENDING','IN_FLIGHT')")
    LiveData<Integer> observePendingCount(String tenantId);

    @Query("SELECT COUNT(*) FROM outbox_event WHERE tenantId = :tenantId AND status IN ('PENDING','IN_FLIGHT')")
    int pendingCount(String tenantId);

    /** Operations that need a person: refused, conflicting, or out of retries. */
    @Query("SELECT COUNT(*) FROM outbox_event WHERE tenantId = :tenantId AND status IN ('REJECTED','CONFLICT','FAILED')")
    LiveData<Integer> observeAttentionCount(String tenantId);

    @Query("SELECT * FROM outbox_event WHERE tenantId = :tenantId ORDER BY seq")
    List<OutboxEventEntity> all(String tenantId);

    @Query("SELECT COUNT(*) FROM outbox_event")
    int totalCount();
}
