package com.ebos.dashboard.data.outbox;

import com.ebos.dashboard.data.db.EbosDatabase;
import com.ebos.dashboard.data.db.entity.OutboxEventEntity;
import com.ebos.dashboard.sync.OutboxStatus;
import com.ebos.dashboard.work.SyncScheduler;

import java.util.UUID;

/**
 * The only way a future feature should change business data from the phone:
 * the local edit and its outbox event are saved in ONE transaction, so there is never a local
 * change that the sync system does not know about, nor an event without its change.
 *
 * <pre>
 *   writer.execute(tenantId, new LocalChange("product", id, "UPDATE", rev, json), () -> productDao.save(p));
 * </pre>
 */
public final class LocalChangeWriter {

    private final EbosDatabase db;
    private final SyncScheduler scheduler;

    public LocalChangeWriter(EbosDatabase db, SyncScheduler scheduler) {
        this.db = db;
        this.scheduler = scheduler;
    }

    /** @return the operationId assigned to the queued change. */
    public String execute(final String tenantId, final LocalChange change, final Runnable localWrite) {
        final String operationId = UUID.randomUUID().toString();
        db.runInTransaction(() -> {
            localWrite.run();
            OutboxEventEntity e = new OutboxEventEntity();
            e.operationId = operationId;
            e.tenantId = tenantId;
            e.entity = change.entity;
            e.entityId = change.entityId;
            e.op = change.op;
            e.baseRevision = change.baseRevision;
            e.payloadJson = change.payloadJson;
            e.createdAtMs = System.currentTimeMillis();
            e.status = OutboxStatus.PENDING;
            e.nextAttemptAtMs = 0;
            db.outboxDao().insert(e);
        });
        if (scheduler != null) {
            scheduler.requestSync(); // after commit, so the worker can see the event
        }
        return operationId;
    }
}
