package com.ebos.dashboard.sync;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Runs one synchronization cycle for one business: send queued local changes first, then
 * download what changed on the server. No Android classes here, so it is unit-testable on the JVM.
 *
 * Guarantees:
 *  - a queued operation is only ever removed/closed on a server verdict (never on a guess);
 *  - retries reuse the same operationId, so the server can de-duplicate;
 *  - a pull page is applied atomically together with its cursor, so a failure part-way leaves the
 *    previously synchronized data intact and the next run continues from the last good cursor.
 */
public final class SyncEngine {

    public static final int PULL_PAGE_SIZE = 500;
    public static final int PUSH_BATCH_SIZE = 50;
    /** Safety valve against a server that keeps saying hasMore. */
    public static final int MAX_PULL_PAGES = 400;
    public static final int MAX_PUSH_BATCHES = 200;

    private final SyncApi api;
    private final SyncStore store;
    private final RetryPolicy retryPolicy;
    private final ConflictPolicy conflictPolicy;
    private final Clock clock;
    private final Set<String> supportedEntities;
    private final ReentrantLock running = new ReentrantLock();

    public SyncEngine(SyncApi api, SyncStore store, RetryPolicy retryPolicy, ConflictPolicy conflictPolicy,
                      Clock clock, Set<String> supportedEntities) {
        this.api = api;
        this.store = store;
        this.retryPolicy = retryPolicy;
        this.conflictPolicy = conflictPolicy;
        this.clock = clock;
        this.supportedEntities = supportedEntities;
    }

    public SyncOutcome run(String tenantId) {
        if (!running.tryLock()) {
            return SyncOutcome.ALREADY_RUNNING;
        }
        try {
            store.recoverInFlight(tenantId);
            try {
                push(tenantId);
                pull(tenantId);
            } catch (SyncApiException e) {
                SyncOutcome outcome = outcomeFor(e);
                store.recordError(tenantId, "SYNC", e.getKind().name(), e.getMessage(), null, clock.nowMs());
                store.recordAttempt(tenantId, outcome, e.getMessage(), clock.nowMs());
                return outcome;
            }
            store.recordAttempt(tenantId, SyncOutcome.SUCCESS, null, clock.nowMs());
            return SyncOutcome.SUCCESS;
        } finally {
            running.unlock();
        }
    }

    // ---------------------------------------------------------------- outbound

    private void push(String tenantId) throws SyncApiException {
        for (int i = 0; i < MAX_PUSH_BATCHES; i++) {
            List<OutboxItem> batch = store.claimDue(tenantId, clock.nowMs(), PUSH_BATCH_SIZE);
            if (batch.isEmpty()) {
                return;
            }
            List<PushResult> results;
            try {
                results = api.push(batch);
            } catch (SyncApiException e) {
                releaseAfterFailure(tenantId, batch, e);
                throw e;
            }
            Map<String, PushResult> byId = new HashMap<>();
            if (results != null) {
                for (PushResult r : results) {
                    byId.put(r.operationId, r);
                }
            }
            List<String> unanswered = new ArrayList<>();
            for (OutboxItem item : batch) {
                PushResult r = byId.get(item.operationId);
                if (r == null) {
                    unanswered.add(item.operationId);
                    continue;
                }
                store.completeOutbox(tenantId, item, r, conflictPolicy.strategyFor(item.entity), clock.nowMs());
            }
            if (!unanswered.isEmpty()) {
                store.releaseUnsent(tenantId, unanswered);
                store.recordError(tenantId, "PUSH", "NO_RESULT",
                        unanswered.size() + " operation(s) were not answered by the server", null, clock.nowMs());
                throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Server did not answer every operation");
            }
        }
    }

    private void releaseAfterFailure(String tenantId, List<OutboxItem> batch, SyncApiException e) {
        if (e.isTransient() && e.getKind() != SyncApiException.Kind.NETWORK) {
            // The server was reached but is struggling: this counts as an attempt, with backoff.
            for (OutboxItem item : batch) {
                boolean exhausted = retryPolicy.isExhausted(item.attemptCount);
                long next = clock.nowMs() + retryPolicy.nextDelayMs(item.attemptCount, e.getRetryAfterSeconds());
                store.releaseForRetry(tenantId, item.operationId, next, e.getMessage(), exhausted);
            }
        } else {
            // Offline, signed out, forbidden, protocol error: nothing was delivered, nothing is lost.
            List<String> ids = new ArrayList<>();
            for (OutboxItem item : batch) {
                ids.add(item.operationId);
            }
            store.releaseUnsent(tenantId, ids);
        }
    }

    // ----------------------------------------------------------------- inbound

    private void pull(String tenantId) throws SyncApiException {
        String cursor = store.getCursor(tenantId);
        for (int i = 0; i < MAX_PULL_PAGES; i++) {
            PullPage page = api.pull(cursor, PULL_PAGE_SIZE, supportedEntities);
            if (page == null || page.cursor == null) {
                throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Pull response had no cursor");
            }
            if (page.hasMore && page.cursor.equals(cursor) && !page.fullResync) {
                throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Pull cursor did not advance");
            }
            try {
                store.applyPage(tenantId, page, clock.nowMs());
            } catch (RuntimeException e) {
                store.recordError(tenantId, "PULL", "APPLY_FAILED", String.valueOf(e.getMessage()), null, clock.nowMs());
                throw new SyncApiException(SyncApiException.Kind.PROTOCOL, 0, 0,
                        "Could not apply downloaded changes: " + e.getMessage(), e);
            }
            cursor = page.cursor;
            if (!page.hasMore) {
                return;
            }
        }
        throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Too many pages in one sync");
    }

    private static SyncOutcome outcomeFor(SyncApiException e) {
        switch (e.getKind()) {
            case NETWORK:
                return SyncOutcome.OFFLINE;
            case UNAUTHORIZED:
                return SyncOutcome.AUTH_REQUIRED;
            case ACCOUNT_DISABLED:
                return SyncOutcome.ACCOUNT_DISABLED;
            case FORBIDDEN:
                return SyncOutcome.FORBIDDEN;
            case RATE_LIMITED:
            case SERVER:
                return SyncOutcome.RETRY_LATER;
            default:
                return SyncOutcome.FAILED;
        }
    }
}
