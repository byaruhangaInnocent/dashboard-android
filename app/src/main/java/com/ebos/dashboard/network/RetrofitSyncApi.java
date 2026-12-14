package com.ebos.dashboard.network;

import com.ebos.dashboard.network.dto.SyncDtos;
import com.ebos.dashboard.sync.OutboxItem;
import com.ebos.dashboard.sync.PullPage;
import com.ebos.dashboard.sync.PushResult;
import com.ebos.dashboard.sync.SyncApi;
import com.ebos.dashboard.sync.SyncApiException;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import retrofit2.Response;

/** SyncApi over the authenticated Retrofit client. */
public final class RetrofitSyncApi implements SyncApi {

    private final MobileApi api;
    private final String deviceId;

    public RetrofitSyncApi(MobileApi api, String deviceId) {
        this.api = api;
        this.deviceId = deviceId;
    }

    @Override
    public PullPage pull(String cursor, int limit, Set<String> supportedEntities) throws SyncApiException {
        String entities = String.join(",", new TreeSet<>(supportedEntities));
        Response<SyncDtos.PullResponse> r;
        try {
            r = api.pull(cursor, limit, entities).execute();
        } catch (IOException e) {
            throw ApiErrors.fromIo(e);
        }
        if (!r.isSuccessful()) {
            throw ApiErrors.fromResponse(r);
        }
        SyncDtos.PullResponse body = r.body();
        if (body == null) {
            throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Empty pull response");
        }
        List<PullPage.BranchInfo> branches = null;
        if (body.branches != null) {
            branches = new ArrayList<>();
            for (SyncDtos.Branch b : body.branches) {
                branches.add(new PullPage.BranchInfo(b.id, b.name));
            }
        }
        List<PullPage.Change> changes = new ArrayList<>();
        if (body.changes != null) {
            for (SyncDtos.Change c : body.changes) {
                changes.add(new PullPage.Change(c.entity, c.id, c.op, c.revision,
                        c.payload == null ? "null" : c.payload.toString()));
            }
        }
        return new PullPage(body.cursor, body.hasMore, body.fullResync, branches, changes);
    }

    @Override
    public List<PushResult> push(List<OutboxItem> operations) throws SyncApiException {
        SyncDtos.PushRequest req = new SyncDtos.PushRequest();
        req.deviceId = deviceId;
        req.operations = new ArrayList<>();
        for (OutboxItem i : operations) {
            SyncDtos.Operation o = new SyncDtos.Operation();
            o.operationId = i.operationId;
            o.entity = i.entity;
            o.entityId = i.entityId;
            o.op = i.op;
            o.baseRevision = i.baseRevision;
            o.payload = JsonParser.parseString(i.payloadJson);
            o.createdAtMs = i.createdAtMs;
            req.operations.add(o);
        }
        Response<SyncDtos.PushResponse> r;
        try {
            r = api.push(req).execute();
        } catch (IOException e) {
            throw ApiErrors.fromIo(e);
        }
        if (!r.isSuccessful()) {
            throw ApiErrors.fromResponse(r);
        }
        SyncDtos.PushResponse body = r.body();
        if (body == null || body.results == null) {
            throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Empty push response");
        }
        List<PushResult> out = new ArrayList<>();
        for (SyncDtos.Result res : body.results) {
            PushResult.Status status;
            try {
                status = PushResult.Status.valueOf(res.status);
            } catch (Exception e) {
                throw new SyncApiException(SyncApiException.Kind.PROTOCOL, "Unknown push status: " + res.status);
            }
            JsonElement sp = res.serverPayload;
            out.add(new PushResult(res.operationId, status, res.serverRevision, res.message,
                    sp == null || sp.isJsonNull() ? null : sp.toString()));
        }
        return out;
    }
}
