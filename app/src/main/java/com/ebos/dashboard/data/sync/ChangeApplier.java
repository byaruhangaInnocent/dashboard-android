package com.ebos.dashboard.data.sync;

import com.ebos.dashboard.sync.PullPage;

/**
 * Applies one downloaded change of one entity type to the local database. Runs inside the page
 * transaction. Implementations must take the tenant from the parameter, never from the payload.
 */
public interface ChangeApplier {
    String entity();

    void apply(String tenantId, PullPage.Change change);

    /** Remove everything this applier stored for the business (full resync, branch removed...). */
    void clearTenant(String tenantId);

    void clearBranch(String tenantId, String branchId);
}
