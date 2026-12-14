package com.ebos.dashboard.data.sync;

import com.ebos.dashboard.auth.AuthRepository;
import com.ebos.dashboard.data.db.EbosDatabase;
import com.ebos.dashboard.data.db.entity.SessionEntity;
import com.ebos.dashboard.sync.SyncEngine;
import com.ebos.dashboard.sync.SyncOutcome;

/** Glue between the signed-in session, the engine, and the consequences of its outcome. */
public final class SyncRunner {

    private final EbosDatabase db;
    private final SyncEngine engine;
    private final AuthRepository auth;

    public SyncRunner(EbosDatabase db, SyncEngine engine, AuthRepository auth) {
        this.db = db;
        this.engine = engine;
        this.auth = auth;
    }

    public SyncOutcome syncNow() {
        SessionEntity session = db.sessionDao().get();
        if (session == null) {
            return SyncOutcome.AUTH_REQUIRED;
        }
        SyncOutcome outcome = engine.run(session.tenantId);
        switch (outcome) {
            case SUCCESS:
                db.sessionDao().touchServerContact(System.currentTimeMillis());
                auth.refreshSession();
                break;
            case AUTH_REQUIRED:
                auth.handleSessionEnded(false);
                break;
            case ACCOUNT_DISABLED:
                auth.handleSessionEnded(true);
                break;
            default:
                break;
        }
        return outcome;
    }
}
