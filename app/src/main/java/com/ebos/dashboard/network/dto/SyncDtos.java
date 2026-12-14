package com.ebos.dashboard.network.dto;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Request/response bodies of the sync endpoints (API v1). Payloads are opaque JSON. */
public final class SyncDtos {
    private SyncDtos() { }

    public static class PullResponse {
        @SerializedName("cursor") public String cursor;
        @SerializedName("hasMore") public boolean hasMore;
        @SerializedName("fullResync") public boolean fullResync;
        /** Present when the page carries the authoritative branch list. */
        @SerializedName("branches") public List<Branch> branches;
        @SerializedName("changes") public List<Change> changes;
    }

    public static class Branch {
        @SerializedName("id") public String id;
        @SerializedName("name") public String name;
    }

    public static class Change {
        @SerializedName("entity") public String entity;
        @SerializedName("id") public String id;
        @SerializedName("op") public String op;
        @SerializedName("revision") public long revision;
        @SerializedName("payload") public JsonElement payload;
    }

    public static class PushRequest {
        @SerializedName("deviceId") public String deviceId;
        @SerializedName("operations") public List<Operation> operations;
    }

    public static class Operation {
        @SerializedName("operationId") public String operationId;
        @SerializedName("entity") public String entity;
        @SerializedName("entityId") public String entityId;
        @SerializedName("op") public String op;
        @SerializedName("baseRevision") public long baseRevision;
        @SerializedName("payload") public JsonElement payload;
        @SerializedName("createdAt") public long createdAtMs;
    }

    public static class PushResponse {
        @SerializedName("results") public List<Result> results;
    }

    public static class Result {
        @SerializedName("operationId") public String operationId;
        /** ACCEPTED, DUPLICATE, REJECTED, CONFLICT */
        @SerializedName("status") public String status;
        @SerializedName("serverRevision") public long serverRevision = -1;
        @SerializedName("message") public String message;
        @SerializedName("serverPayload") public JsonElement serverPayload;
    }
}
