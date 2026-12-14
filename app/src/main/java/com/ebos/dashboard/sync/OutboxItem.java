package com.ebos.dashboard.sync;

/** One queued outbound operation, as the engine sees it. */
public final class OutboxItem {
    public final String operationId;
    public final String tenantId;
    public final String entity;
    public final String entityId;
    /** CREATE, UPDATE or DELETE (the vocabulary is defined per entity by the server contract). */
    public final String op;
    /** Server revision the local change was based on; -1 when creating. */
    public final long baseRevision;
    public final String payloadJson;
    public final long createdAtMs;
    /** Attempts including the current one (claimDue increments it). */
    public final int attemptCount;

    public OutboxItem(String operationId, String tenantId, String entity, String entityId, String op,
                      long baseRevision, String payloadJson, long createdAtMs, int attemptCount) {
        this.operationId = operationId;
        this.tenantId = tenantId;
        this.entity = entity;
        this.entityId = entityId;
        this.op = op;
        this.baseRevision = baseRevision;
        this.payloadJson = payloadJson;
        this.createdAtMs = createdAtMs;
        this.attemptCount = attemptCount;
    }
}
