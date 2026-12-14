package com.ebos.dashboard.sync;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Scriptable server. Each queued pull/push step is consumed in order. */
class FakeSyncApi implements SyncApi {

    final List<Object> pullScript = new ArrayList<>();   // PullPage or SyncApiException
    final List<Object> pushScript = new ArrayList<>();   // List<PushResult> or SyncApiException
    final List<String> pullCursors = new ArrayList<>();
    final List<List<String>> pushedIds = new ArrayList<>();

    @Override
    public PullPage pull(String cursor, int limit, Set<String> supportedEntities) throws SyncApiException {
        pullCursors.add(cursor);
        Object step = pullScript.remove(0);
        if (step instanceof SyncApiException) {
            throw (SyncApiException) step;
        }
        return (PullPage) step;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<PushResult> push(List<OutboxItem> operations) throws SyncApiException {
        List<String> ids = new ArrayList<>();
        for (OutboxItem i : operations) {
            ids.add(i.operationId);
        }
        pushedIds.add(ids);
        Object step = pushScript.remove(0);
        if (step instanceof SyncApiException) {
            throw (SyncApiException) step;
        }
        return (List<PushResult>) step;
    }
}
