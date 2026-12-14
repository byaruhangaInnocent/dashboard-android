package com.ebos.dashboard.sync;

import java.util.List;

/**
 * All local persistence the engine needs. Every method is scoped by tenantId so one business's
 * queue, cursor and data can never be touched while syncing another.
 * The Room implementation makes each method one database transaction.
 */
public interface SyncStore {

    /** Puts IN_FLIGHT operations (left behind by a killed process) back to PENDING. */
    int recoverInFlight(String tenantId);

    /** Null before the first successful pull. */
    String getCursor(String tenantId);

    /**
     * Atomically claims up to {@code limit} operations that are due, oldest first, marks them
     * IN_FLIGHT and increments their attempt count. Operations on a record that has an earlier
     * unresolved (CONFLICT/REJECTED/FAILED/IN_FLIGHT/waiting) operation are not returned, so changes
     * to one record are always sent in order.
     */
    List<OutboxItem> claimDue(String tenantId, long nowMs, int limit);

    /** Records the server verdict: ACCEPTED/DUPLICATE -> DONE; REJECTED; CONFLICT (+ conflict record). */
    void completeOutbox(String tenantId, OutboxItem item, PushResult result, ConflictStrategy strategy, long nowMs);

    /** Transient failure: back to PENDING at nextAttemptMs, or FAILED when exhausted. */
    void releaseForRetry(String tenantId, String operationId, long nextAttemptMs, String error, boolean exhausted);

    /** The operation was not delivered (offline, auth): back to PENDING without using up an attempt. */
    void releaseUnsent(String tenantId, List<String> operationIds);

    /**
     * One transaction: discard synced data if page.fullResync, apply the changes, replace the
     * branch list, and persist page.cursor. If anything throws, nothing is kept and the cursor
     * does not move.
     */
    void applyPage(String tenantId, PullPage page, long nowMs);

    void recordAttempt(String tenantId, SyncOutcome outcome, String message, long nowMs);

    void recordError(String tenantId, String phase, String code, String message, String operationId, long nowMs);
}
