package com.ebos.dashboard.sync;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Test double that mimics the contract of the Room store, including per-tenant separation. */
class InMemorySyncStore implements SyncStore {

    static final class Row {
        OutboxItem item;
        String status = OutboxStatus.PENDING;
        int attempts;
        long nextAttemptMs;
        String error;
    }

    final Map<String, String> cursors = new HashMap<>();
    final List<Row> outbox = new ArrayList<>();
    final Map<String, List<PullPage.Change>> applied = new HashMap<>();
    final Map<String, List<PullPage.BranchInfo>> branches = new HashMap<>();
    final List<String> errors = new ArrayList<>();
    final List<String> conflicts = new ArrayList<>();
    SyncOutcome lastOutcome;
    int wipes;
    boolean failApply;

    void enqueue(String tenantId, String opId, String entity, String entityId) {
        Row r = new Row();
        r.item = new OutboxItem(opId, tenantId, entity, entityId, "UPDATE", 1, "{}", 0, 0);
        outbox.add(r);
    }

    Row row(String opId) {
        for (Row r : outbox) {
            if (r.item.operationId.equals(opId)) {
                return r;
            }
        }
        throw new IllegalStateException("no row " + opId);
    }

    @Override
    public int recoverInFlight(String tenantId) {
        int n = 0;
        for (Row r : outbox) {
            if (r.item.tenantId.equals(tenantId) && OutboxStatus.IN_FLIGHT.equals(r.status)) {
                r.status = OutboxStatus.PENDING;
                n++;
            }
        }
        return n;
    }

    @Override
    public String getCursor(String tenantId) {
        return cursors.get(tenantId);
    }

    @Override
    public List<OutboxItem> claimDue(String tenantId, long nowMs, int limit) {
        List<OutboxItem> out = new ArrayList<>();
        for (Row r : outbox) {
            if (out.size() >= limit) {
                break;
            }
            if (!r.item.tenantId.equals(tenantId) || !OutboxStatus.PENDING.equals(r.status) || r.nextAttemptMs > nowMs) {
                continue;
            }
            r.status = OutboxStatus.IN_FLIGHT;
            r.attempts++;
            out.add(new OutboxItem(r.item.operationId, r.item.tenantId, r.item.entity, r.item.entityId, r.item.op,
                    r.item.baseRevision, r.item.payloadJson, r.item.createdAtMs, r.attempts));
        }
        return out;
    }

    @Override
    public void completeOutbox(String tenantId, OutboxItem item, PushResult result, ConflictStrategy strategy, long nowMs) {
        Row r = row(item.operationId);
        switch (result.status) {
            case ACCEPTED:
            case DUPLICATE:
                r.status = OutboxStatus.DONE;
                break;
            case REJECTED:
                r.status = OutboxStatus.REJECTED;
                r.error = result.message;
                break;
            default:
                r.status = OutboxStatus.CONFLICT;
                conflicts.add(item.operationId + ":" + strategy);
        }
    }

    @Override
    public void releaseForRetry(String tenantId, String operationId, long nextAttemptMs, String error, boolean exhausted) {
        Row r = row(operationId);
        r.status = exhausted ? OutboxStatus.FAILED : OutboxStatus.PENDING;
        r.nextAttemptMs = nextAttemptMs;
        r.error = error;
    }

    @Override
    public void releaseUnsent(String tenantId, List<String> operationIds) {
        for (String id : operationIds) {
            Row r = row(id);
            r.status = OutboxStatus.PENDING;
            r.attempts = Math.max(0, r.attempts - 1);
        }
    }

    @Override
    public void applyPage(String tenantId, PullPage page, long nowMs) {
        if (failApply) {
            throw new IllegalStateException("disk full");
        }
        if (page.fullResync) {
            applied.remove(tenantId);
            wipes++;
        }
        List<PullPage.Change> list = applied.get(tenantId);
        if (list == null) {
            list = new ArrayList<>();
            applied.put(tenantId, list);
        }
        list.addAll(page.changes);
        if (page.branches != null) {
            branches.put(tenantId, page.branches);
        }
        cursors.put(tenantId, page.cursor);
    }

    @Override
    public void recordAttempt(String tenantId, SyncOutcome outcome, String message, long nowMs) {
        lastOutcome = outcome;
    }

    @Override
    public void recordError(String tenantId, String phase, String code, String message, String operationId, long nowMs) {
        errors.add(phase + ":" + code);
    }
}
