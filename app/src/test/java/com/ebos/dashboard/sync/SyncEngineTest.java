package com.ebos.dashboard.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

public class SyncEngineTest {

    private static final String T1 = "tenant-1";
    private static final String T2 = "tenant-2";

    private FakeSyncApi api;
    private InMemorySyncStore store;
    private long now;
    private SyncEngine engine;

    @Before
    public void setUp() {
        api = new FakeSyncApi();
        store = new InMemorySyncStore();
        now = 1_000_000L;
        engine = new SyncEngine(api, store, new RetryPolicy(1000, 60_000, 3, 0, new java.util.Random(1)),
                ConflictPolicy.defaults(), () -> now, new HashSet<>(Collections.singletonList("daily_metric")));
    }

    private static PullPage page(String cursor, boolean more, boolean full, String... changeIds) {
        List<PullPage.Change> changes = new ArrayList<>();
        for (String id : changeIds) {
            changes.add(new PullPage.Change("daily_metric", id, "UPSERT", 1, "{}"));
        }
        return new PullPage(cursor, more, full,
                Collections.singletonList(new PullPage.BranchInfo("b1", "Main")), changes);
    }

    private static PushResult res(String id, PushResult.Status s) {
        return new PushResult(id, s, 5, null, null);
    }

    // ---------------------------------------------------------------- inbound

    @Test
    public void initialSyncDownloadsAllPagesAndStoresFinalCursor() {
        api.pullScript.add(page("c1", true, true, "b1|2026-12-01"));
        api.pullScript.add(page("c2", false, false, "b1|2026-12-02"));

        assertEquals(SyncOutcome.SUCCESS, engine.run(T1));

        assertEquals(Arrays.asList(null, "c1"), api.pullCursors);
        assertEquals("c2", store.getCursor(T1));
        assertEquals(2, store.applied.get(T1).size());
        assertEquals(1, store.wipes);
    }

    @Test
    public void incrementalSyncStartsFromStoredCursor() {
        store.cursors.put(T1, "c9");
        api.pullScript.add(page("c10", false, false));

        engine.run(T1);

        assertEquals(Collections.singletonList("c9"), api.pullCursors);
        assertEquals("c10", store.getCursor(T1));
    }

    @Test
    public void failureMidDownloadKeepsLastGoodCursorAndData() {
        api.pullScript.add(page("c1", true, true, "b1|2026-12-01"));
        api.pullScript.add(new SyncApiException(SyncApiException.Kind.NETWORK, "timeout"));

        assertEquals(SyncOutcome.OFFLINE, engine.run(T1));

        assertEquals("c1", store.getCursor(T1));
        assertEquals(1, store.applied.get(T1).size());

        // Next run resumes from c1, not from scratch.
        api.pullScript.add(page("c2", false, false, "b1|2026-12-02"));
        assertEquals(SyncOutcome.SUCCESS, engine.run(T1));
        assertEquals("c1", api.pullCursors.get(api.pullCursors.size() - 1));
    }

    @Test
    public void applyFailureDoesNotAdvanceCursor() {
        store.cursors.put(T1, "c1");
        store.failApply = true;
        api.pullScript.add(page("c2", false, false, "b1|2026-12-02"));

        assertEquals(SyncOutcome.FAILED, engine.run(T1));
        assertEquals("c1", store.getCursor(T1));
        assertTrue(store.errors.contains("PULL:APPLY_FAILED"));
    }

    @Test
    public void cursorThatDoesNotAdvanceIsRejectedInsteadOfLooping() {
        store.cursors.put(T1, "c1");
        api.pullScript.add(page("c1", true, false));

        assertEquals(SyncOutcome.FAILED, engine.run(T1));
    }

    @Test
    public void tenantsHaveIndependentCursorsAndData() {
        api.pullScript.add(page("a1", false, true, "b1|2026-12-01"));
        engine.run(T1);
        api.pullScript.add(page("z1", false, true, "b9|2026-12-01"));
        engine.run(T2);

        assertEquals("a1", store.getCursor(T1));
        assertEquals("z1", store.getCursor(T2));
        assertEquals("b1|2026-12-01", store.applied.get(T1).get(0).id);
        assertEquals("b9|2026-12-01", store.applied.get(T2).get(0).id);
    }

    @Test
    public void unauthorizedChangesNothing() {
        store.cursors.put(T1, "c1");
        api.pullScript.add(new SyncApiException(SyncApiException.Kind.UNAUTHORIZED, "expired"));

        assertEquals(SyncOutcome.AUTH_REQUIRED, engine.run(T1));
        assertEquals("c1", store.getCursor(T1));
    }

    @Test
    public void disabledAccountIsReportedSoTheAppCanWipe() {
        api.pullScript.add(new SyncApiException(SyncApiException.Kind.ACCOUNT_DISABLED, "removed"));
        assertEquals(SyncOutcome.ACCOUNT_DISABLED, engine.run(T1));
    }

    // --------------------------------------------------------------- outbound

    @Test
    public void acceptedOperationIsClosed() {
        store.enqueue(T1, "op-1", "product", "p1");
        api.pushScript.add(Collections.singletonList(res("op-1", PushResult.Status.ACCEPTED)));
        api.pullScript.add(page("c1", false, true));

        assertEquals(SyncOutcome.SUCCESS, engine.run(T1));
        assertEquals(OutboxStatus.DONE, store.row("op-1").status);
    }

    @Test
    public void offlineKeepsOperationAndRetriesWithTheSameOperationId() {
        store.enqueue(T1, "op-1", "product", "p1");
        api.pushScript.add(new SyncApiException(SyncApiException.Kind.NETWORK, "offline"));

        assertEquals(SyncOutcome.OFFLINE, engine.run(T1));
        assertEquals(OutboxStatus.PENDING, store.row("op-1").status);
        assertEquals("going offline must not use up retry attempts", 0, store.row("op-1").attempts);

        api.pushScript.add(Collections.singletonList(res("op-1", PushResult.Status.ACCEPTED)));
        api.pullScript.add(page("c1", false, true));
        assertEquals(SyncOutcome.SUCCESS, engine.run(T1));

        assertEquals(Arrays.asList("op-1"), api.pushedIds.get(0));
        assertEquals(Arrays.asList("op-1"), api.pushedIds.get(1));
        assertEquals(OutboxStatus.DONE, store.row("op-1").status);
    }

    @Test
    public void duplicateVerdictCountsAsSuccess() {
        store.enqueue(T1, "op-1", "product", "p1");
        api.pushScript.add(Collections.singletonList(res("op-1", PushResult.Status.DUPLICATE)));
        api.pullScript.add(page("c1", false, true));

        engine.run(T1);
        assertEquals(OutboxStatus.DONE, store.row("op-1").status);
    }

    @Test
    public void serverErrorBacksOffAndEventuallyParksTheOperationAsFailed() {
        store.enqueue(T1, "op-1", "product", "p1");
        SyncApiException boom = new SyncApiException(SyncApiException.Kind.SERVER, 503, 0, "down", null);

        for (int attempt = 1; attempt <= 3; attempt++) {
            api.pushScript.add(boom);
            assertEquals(SyncOutcome.RETRY_LATER, engine.run(T1));
            now += 10 * 60 * 1000L; // past any backoff
        }

        assertEquals("kept, not deleted", OutboxStatus.FAILED, store.row("op-1").status);
        assertEquals(3, store.row("op-1").attempts);
    }

    @Test
    public void backoffDelaysTheNextAttempt() {
        store.enqueue(T1, "op-1", "product", "p1");
        api.pushScript.add(new SyncApiException(SyncApiException.Kind.SERVER, 503, 0, "down", null));
        engine.run(T1);

        long next = store.row("op-1").nextAttemptMs;
        assertTrue(next > now);

        // Too early: nothing is sent.
        int calls = api.pushedIds.size();
        api.pullScript.add(page("c1", false, true));
        engine.run(T1);
        assertEquals(calls, api.pushedIds.size());
    }

    @Test
    public void rejectedOperationIsKeptWithTheServerReason() {
        store.enqueue(T1, "op-1", "product", "p1");
        api.pushScript.add(Collections.singletonList(
                new PushResult("op-1", PushResult.Status.REJECTED, -1, "name required", null)));
        api.pullScript.add(page("c1", false, true));

        engine.run(T1);
        assertEquals(OutboxStatus.REJECTED, store.row("op-1").status);
        assertEquals("name required", store.row("op-1").error);
    }

    @Test
    public void conflictOnFinancialRecordRequiresManualReview() {
        store.enqueue(T1, "op-1", "stock_adjustment", "s1");
        api.pushScript.add(Collections.singletonList(
                new PushResult("op-1", PushResult.Status.CONFLICT, 7, "stale", "{\"qty\":4}")));
        api.pullScript.add(page("c1", false, true));

        engine.run(T1);
        assertEquals(OutboxStatus.CONFLICT, store.row("op-1").status);
        assertEquals(Collections.singletonList("op-1:MANUAL_REVIEW"), store.conflicts);
    }

    @Test
    public void killedProcessDoesNotStrandInFlightOperations() {
        store.enqueue(T1, "op-1", "product", "p1");
        store.row("op-1").status = OutboxStatus.IN_FLIGHT; // app died mid-sync

        api.pushScript.add(Collections.singletonList(res("op-1", PushResult.Status.ACCEPTED)));
        api.pullScript.add(page("c1", false, true));
        engine.run(T1);

        assertEquals(OutboxStatus.DONE, store.row("op-1").status);
    }

    @Test
    public void otherTenantsOperationsAreNeverSent() {
        store.enqueue(T2, "op-other", "product", "p1");
        api.pullScript.add(page("c1", false, true));

        engine.run(T1);

        assertTrue(api.pushedIds.isEmpty());
        assertEquals(OutboxStatus.PENDING, store.row("op-other").status);
    }

    @Test
    public void unansweredOperationIsKeptAndReportedAsProtocolFailure() {
        store.enqueue(T1, "op-1", "product", "p1");
        store.enqueue(T1, "op-2", "product", "p2");
        api.pushScript.add(Collections.singletonList(res("op-1", PushResult.Status.ACCEPTED)));

        assertEquals(SyncOutcome.FAILED, engine.run(T1));
        assertEquals(OutboxStatus.DONE, store.row("op-1").status);
        assertEquals(OutboxStatus.PENDING, store.row("op-2").status);
    }

    @Test
    public void pushHappensBeforePull() {
        store.enqueue(T1, "op-1", "product", "p1");
        api.pushScript.add(new SyncApiException(SyncApiException.Kind.UNAUTHORIZED, "expired"));

        engine.run(T1);
        assertTrue("pull must not run after a failed push", api.pullCursors.isEmpty());
        assertNull(store.getCursor(T1));
    }
}
