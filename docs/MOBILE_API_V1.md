# EBOS Dashboard – Mobile API v1 (PROPOSED)

Status: **implemented in the server-mobile package (see SERVER_CHANGES.md); not yet run against a live server.** The Android client
(`network/MobileApi.java`) is written against this document. Nothing in the existing web
application, its session login, or the desktop `POST /api/sync` snapshot ingestion is changed.

Base path: `/api/mobile/v1`. JSON, UTF-8, HTTPS only in release builds.
Errors: `{"error":"<code>","message":"<human text>"}` with codes
`invalid_credentials`, `invalid_token`, `unauthorized`, `forbidden`, `tenant_removed`, `dashboard_disabled`, `rate_limited` (429 + Retry-After), `invalid_request`, `server_error`.

## Authentication
Stateless bearer tokens, separate from the browser session/CSRF flow (the mobile chain is a new
`SecurityFilterChain` matched on `/api/mobile/**`; the existing chain and CSP are untouched).

| Endpoint | Auth | Purpose |
|---|---|---|
| `POST /auth/login` | none, rate limited | `{email,password,deviceId,deviceName,appVersion,platform}` -> `{accessToken,accessExpiresInSeconds,refreshToken,refreshExpiresInSeconds,session}` |
| `POST /auth/refresh` | refresh token | `{refreshToken,deviceId}` -> new token pair. **Rotation**: the old refresh token dies; re-use of a rotated token revokes the whole device session. |
| `POST /auth/logout` | refresh token | `{refreshToken}` -> 204. Revokes that device session. |
| `GET /me` | bearer | Current `session` object (below). 401 once revoked, 403 `account_disabled` when user/tenant is disabled. |

Access token: short-lived (about 15 min). Refresh token: opaque random, stored server-side only as a hash,
bound to `deviceId`. Passwords and hashes never leave the server. New table `mobile_sessions`
(id, user_id, device_id, device_name, refresh_hash, created_at, last_used_at, revoked_at) is the only
required schema addition.

`session`: `userId,email,displayName,role,tenantId,tenantName,dashboardEnabled,
permissions{dashboard,cashbank,inventory,salesHistory,reports,subscriptions},widgets[]|null,entitlementState`.
Values come from the existing `User` flags, `dashboard_widgets` (`KPI_WIDGETS`) and `EntitlementGate`.

## Authorization (server-side, every request)
Tenant and user are taken from the token, never from request parameters. Branch ids are validated against
the user's tenant. Fields the user may not see (per `permissions` / `widgets`) are **omitted** (null), never zero.
Disabled user, disabled/deleted tenant, or lapsed entitlement -> 403 `account_disabled`.

## Sync
### `GET /sync/pull?cursor=&limit=&entities=daily_metric`
`cursor` empty = initial sync. Response:
`{cursor, hasMore, fullResync, branches:[{id,name}]|absent, changes:[{entity,id,op:"UPSERT"|"DELETE",revision,payload}]}`
- `branches` is the authoritative authorised list; the client removes local branches not in it.
- `fullResync:true` tells the client to discard local data for the tenant first (e.g. cursor too old).
- `cursor` is opaque; the client stores it only after the page is applied (atomically).

Entity `daily_metric` (id `branchId|yyyy-MM-dd`) payload: `sales, profit, realizedProfit, expenses, collected,
outstanding, cash, bank, mobile, stock, customerDebt, supplierDebt` as decimal strings, copied from
`daily_snapshots` exactly as the server holds them (no recalculation).

`daily_snapshots` has no update timestamp or revision column. To avoid a migration, the server cursor encodes
the newest `snapshot_date` already delivered; each pull re-sends a trailing window of recent days (default 14)
and `revision` is a stable hash of the payload, so unchanged rows are idempotent no-ops on the client.

Entity `inventory_branch` (id = branch id): one change per branch with that branch's **latest** snapshot inventory, the
same source as the web inventory page. Payload: `asOf`, `thresholdDays`, `stockValue`,
`products[{key,code,name,category,qty,reorder,cost,minPrice,price,value}]`,
`dead[{key,name,days,value,never}]`. Decimals are strings copied from the server; a missing figure is omitted, never zero.
Each change replaces the branch's whole list on the phone. It is sent on the **final page** of a pull, and only for
branches whose content changed since the app last received it (the cursor remembers a short revision per branch).
Requires the INVENTORY permission; the user's dashboard/inventory permissions and visible items are part of the cursor
fingerprint, so a change in what the user may see makes the server ask the app to re-download (`fullResync`).

Report figures: users with the Reports permission receive sales, profit, expenses, cash, bank, mobile, stock, customerDebt and
supplierDebt in `daily_metric` regardless of dashboard-item restrictions (the web reports are not limited by dashboard items).
The phone then computes the sales report, profit and loss (revenue, cost of goods = revenue - profit, gross profit = profit,
net profit = profit - expenses) and business value (assets = stock + cash + bank + mobile + customer debts; liabilities =
supplier debts; net = assets - liabilities, from each branch's newest day) exactly as the web does.

### `POST /sync/push`
`{deviceId, operations:[{operationId,entity,entityId,op,baseRevision,payload,createdAt}]}` ->
`{results:[{operationId,status:ACCEPTED|DUPLICATE|REJECTED|CONFLICT,serverRevision,message,serverPayload}]}`
`operationId` is the idempotency key: replays return `DUPLICATE`. **Release 1 accepts no entity writes**:
every operation is answered `REJECTED` ("not supported"). The endpoint exists so the framework is exercised end to end.
Pushed data is never written into `daily_snapshots`; future entities get their own tables.

## Conflict strategy
Financial/inventory entities: server validates against `baseRevision`; mismatch -> `CONFLICT` + `serverPayload`,
client parks it for manual review (never last-write-wins). Only designated non-financial entities may be server-wins.
