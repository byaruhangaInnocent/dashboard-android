package com.ebos.dashboard.data.outbox;

/** Describes the server-bound half of a local business change. */
public final class LocalChange {
    public final String entity;
    public final String entityId;
    /** CREATE, UPDATE or DELETE. */
    public final String op;
    public final long baseRevision;
    public final String payloadJson;

    public LocalChange(String entity, String entityId, String op, long baseRevision, String payloadJson) {
        this.entity = entity;
        this.entityId = entityId;
        this.op = op;
        this.baseRevision = baseRevision;
        this.payloadJson = payloadJson;
    }
}
