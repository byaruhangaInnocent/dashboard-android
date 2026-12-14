package com.ebos.dashboard.data.sync;

import com.ebos.dashboard.data.db.EbosDatabase;
import com.ebos.dashboard.data.db.entity.BranchEntity;
import com.ebos.dashboard.data.db.entity.OutboxEventEntity;
import com.ebos.dashboard.data.db.entity.SyncConflictEntity;
import com.ebos.dashboard.data.db.entity.SyncErrorEntity;
import com.ebos.dashboard.data.db.entity.SyncStateEntity;
import com.ebos.dashboard.sync.ConflictStrategy;
import com.ebos.dashboard.sync.OutboxItem;
import com.ebos.dashboard.sync.OutboxStatus;
import com.ebos.dashboard.sync.PullPage;
import com.ebos.dashboard.sync.PushResult;
import com.ebos.dashboard.sync.SyncOutcome;
import com.ebos.dashboard.sync.SyncStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Room-backed SyncStore. Each public method is a single database transaction. */
public final class RoomSyncStore implements SyncStore {

    private static final long COMPLETED_RETENTION_MS = 7L * 24 * 60 * 60 * 1000;
    private static final int ERROR_LOG_SIZE = 200;

    private final EbosDatabase db;
    private final Map<String, ChangeApplier> appliers = new HashMap<>();

    public RoomSyncStore(EbosDatabase db, List<ChangeApplier> appliers) {
        this.db = db;
        for (ChangeApplier a : appliers) {
            this.appliers.put(a.entity(), a);
        }
    }

    public Set<String> supportedEntities() {
        return new HashSet<>(appliers.keySet());
    }

    @Override
    public int recoverInFlight(String tenantId) {
        return db.outboxDao().resetInFlight(tenantId);
    }

    @Override
    public String getCursor(String tenantId) {
        SyncStateEntity s = db.syncStateDao().get(tenantId);
        return s == null ? null : s.cursor;
    }

    @Override
    public List<OutboxItem> claimDue(final String tenantId, final long nowMs, final int limit) {
        return db.runInTransaction(() -> {
            List<OutboxEventEntity> due = db.outboxDao().due(tenantId, nowMs, limit);
            List<OutboxItem> items = new ArrayList<>();
            for (OutboxEventEntity e : due) {
                db.outboxDao().markInFlight(e.operationId, nowMs);
                items.add(new OutboxItem(e.operationId, e.tenantId, e.entity, e.entityId, e.op,
                        e.baseRevision, e.payloadJson, e.createdAtMs, e.attemptCount + 1));
            }
            return items;
        });
    }

    @Override
    public void completeOutbox(final String tenantId, final OutboxItem item, final PushResult result,
                               final ConflictStrategy strategy, final long nowMs) {
        db.runInTransaction(() -> {
            switch (result.status) {
                case ACCEPTED:
                case DUPLICATE:
                    db.outboxDao().setVerdict(tenantId, item.operationId, OutboxStatus.DONE, null,
                            result.serverRevision, nowMs);
                    db.outboxDao().purgeCompleted(tenantId, nowMs - COMPLETED_RETENTION_MS);
                    break;
                case REJECTED:
                    db.outboxDao().setVerdict(tenantId, item.operationId, OutboxStatus.REJECTED,
                            result.message, result.serverRevision, nowMs);
                    logError(tenantId, "PUSH", "REJECTED", result.message, item.operationId, nowMs);
                    break;
                default: // CONFLICT
                    db.outboxDao().setVerdict(tenantId, item.operationId, OutboxStatus.CONFLICT,
                            result.message, result.serverRevision, nowMs);
                    SyncConflictEntity c = new SyncConflictEntity();
                    c.tenantId = tenantId;
                    c.operationId = item.operationId;
                    c.entity = item.entity;
                    c.entityId = item.entityId;
                    c.localPayloadJson = item.payloadJson;
                    c.serverPayloadJson = result.serverPayloadJson;
                    c.serverRevision = result.serverRevision;
                    c.detectedAtMs = nowMs;
                    c.strategy = strategy.name();
                    db.syncConflictDao().insert(c);
            }
        });
    }

    @Override
    public void releaseForRetry(final String tenantId, final String operationId, final long nextAttemptMs,
                                final String error, final boolean exhausted) {
        db.outboxDao().setRetryState(tenantId, operationId,
                exhausted ? OutboxStatus.FAILED : OutboxStatus.PENDING, nextAttemptMs, error);
    }

    @Override
    public void releaseUnsent(final String tenantId, final List<String> operationIds) {
        db.runInTransaction(() -> {
            for (String id : operationIds) {
                db.outboxDao().releaseUnsent(tenantId, id);
            }
        });
    }

    @Override
    public void applyPage(final String tenantId, final PullPage page, final long nowMs) {
        db.runInTransaction(() -> {
            if (page.fullResync) {
                for (ChangeApplier a : appliers.values()) {
                    a.clearTenant(tenantId);
                }
                db.branchDao().deleteForTenant(tenantId);
                // Deliberately NOT touched: outbox_event, sync_conflict. Unsent work survives a resync.
            }

            if (page.branches != null) {
                Set<String> keep = new HashSet<>();
                List<BranchEntity> rows = new ArrayList<>();
                for (PullPage.BranchInfo b : page.branches) {
                    BranchEntity e = new BranchEntity();
                    e.id = b.id;
                    e.tenantId = tenantId;
                    e.name = b.name == null ? "" : b.name;
                    rows.add(e);
                    keep.add(b.id);
                }
                for (String existing : db.branchDao().idsForTenant(tenantId)) {
                    if (!keep.contains(existing)) {
                        for (ChangeApplier a : appliers.values()) {
                            a.clearBranch(tenantId, existing);
                        }
                        db.branchDao().delete(tenantId, existing);
                    }
                }
                db.branchDao().upsertAll(rows);
            }

            for (PullPage.Change change : page.changes) {
                ChangeApplier applier = appliers.get(change.entity);
                if (applier != null) {
                    applier.apply(tenantId, change);
                }
                // Unknown entity types are skipped: the client only asks for what it supports.
            }

            SyncStateEntity s = db.syncStateDao().get(tenantId);
            if (s == null) {
                s = new SyncStateEntity();
                s.tenantId = tenantId;
            }
            s.cursor = page.cursor;
            db.syncStateDao().save(s);
        });
    }

    @Override
    public void recordAttempt(final String tenantId, final SyncOutcome outcome, final String message, final long nowMs) {
        db.runInTransaction(() -> {
            SyncStateEntity s = db.syncStateDao().get(tenantId);
            if (s == null) {
                s = new SyncStateEntity();
                s.tenantId = tenantId;
            }
            s.lastAttemptAtMs = nowMs;
            s.lastOutcome = outcome.name();
            s.lastMessage = message;
            if (outcome == SyncOutcome.SUCCESS) {
                s.lastSuccessAtMs = nowMs;
            }
            db.syncStateDao().save(s);
        });
    }

    @Override
    public void recordError(String tenantId, String phase, String code, String message, String operationId, long nowMs) {
        logError(tenantId, phase, code, message, operationId, nowMs);
    }

    private void logError(String tenantId, String phase, String code, String message, String operationId, long nowMs) {
        SyncErrorEntity e = new SyncErrorEntity();
        e.tenantId = tenantId;
        e.occurredAtMs = nowMs;
        e.phase = phase;
        e.code = code;
        e.message = message;
        e.operationId = operationId;
        db.syncErrorDao().insert(e);
        db.syncErrorDao().trim(tenantId, ERROR_LOG_SIZE);
    }
}
