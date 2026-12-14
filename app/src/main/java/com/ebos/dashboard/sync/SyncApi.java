package com.ebos.dashboard.sync;

import java.util.List;
import java.util.Set;

/** What the engine needs from the network. Implemented over Retrofit in the app, faked in tests. */
public interface SyncApi {

    /** @param cursor null for the first (full) download. */
    PullPage pull(String cursor, int limit, Set<String> supportedEntities) throws SyncApiException;

    /** Results may arrive in any order and may omit operations; the engine matches by operationId. */
    List<PushResult> push(List<OutboxItem> operations) throws SyncApiException;
}
