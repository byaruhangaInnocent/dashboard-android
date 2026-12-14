package com.ebos.dashboard.sync;

import java.util.Collections;
import java.util.List;

/** One page of inbound changes. Payloads stay as raw JSON; entity appliers parse them. */
public final class PullPage {

    public static final class Change {
        public final String entity;
        public final String id;
        /** UPSERT or DELETE. */
        public final String op;
        public final long revision;
        public final String payloadJson;

        public Change(String entity, String id, String op, long revision, String payloadJson) {
            this.entity = entity;
            this.id = id;
            this.op = op;
            this.revision = revision;
            this.payloadJson = payloadJson;
        }

        public boolean isDelete() { return "DELETE".equals(op); }
    }

    public static final class BranchInfo {
        public final String id;
        public final String name;

        public BranchInfo(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    /** Opaque to the client: store it, send it back. */
    public final String cursor;
    public final boolean hasMore;
    /** The local synced data of this business must be discarded before this page is applied. */
    public final boolean fullResync;
    /** Complete list of branches the user may access, or null when the page does not carry it. */
    public final List<BranchInfo> branches;
    public final List<Change> changes;

    public PullPage(String cursor, boolean hasMore, boolean fullResync, List<BranchInfo> branches, List<Change> changes) {
        this.cursor = cursor;
        this.hasMore = hasMore;
        this.fullResync = fullResync;
        this.branches = branches;
        this.changes = changes == null ? Collections.<Change>emptyList() : changes;
    }
}
