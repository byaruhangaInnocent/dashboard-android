package com.ebos.dashboard.sync;

/** The server's verdict on one submitted operation. */
public final class PushResult {

    public enum Status {
        /** Applied by the server. */
        ACCEPTED,
        /** The server had already applied this operationId (safe retry). Treated as success. */
        DUPLICATE,
        /** Failed validation or business rules. Will never succeed unchanged. */
        REJECTED,
        /** Based on an out-of-date revision of the record. */
        CONFLICT
    }

    public final String operationId;
    public final Status status;
    public final long serverRevision;
    public final String message;
    /** Current server state of the record for CONFLICT, if the server supplied it. */
    public final String serverPayloadJson;

    public PushResult(String operationId, Status status, long serverRevision, String message, String serverPayloadJson) {
        this.operationId = operationId;
        this.status = status;
        this.serverRevision = serverRevision;
        this.message = message;
        this.serverPayloadJson = serverPayloadJson;
    }
}
