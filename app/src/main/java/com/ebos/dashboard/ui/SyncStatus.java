package com.ebos.dashboard.ui;

/** Everything the status card shows, computed in one place. */
public final class SyncStatus {

    /** Beyond this age, displayed figures are flagged as possibly stale. */
    public static final long STALE_AFTER_MS = 24L * 60 * 60 * 1000;

    public final boolean online;
    public final boolean syncing;
    public final long lastSuccessAtMs;
    public final int pending;
    public final int needsAttention;
    public final long nowMs;

    public SyncStatus(boolean online, boolean syncing, long lastSuccessAtMs, int pending, int needsAttention, long nowMs) {
        this.online = online;
        this.syncing = syncing;
        this.lastSuccessAtMs = lastSuccessAtMs;
        this.pending = pending;
        this.needsAttention = needsAttention;
        this.nowMs = nowMs;
    }

    public boolean neverSynced() {
        return lastSuccessAtMs <= 0;
    }

    public boolean stale() {
        return neverSynced() || nowMs - lastSuccessAtMs > STALE_AFTER_MS;
    }
}
