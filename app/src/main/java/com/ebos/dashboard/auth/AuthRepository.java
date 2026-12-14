package com.ebos.dashboard.auth;

import android.os.Build;

import com.ebos.dashboard.BuildConfig;
import com.ebos.dashboard.data.db.EbosDatabase;
import com.ebos.dashboard.data.db.entity.SessionEntity;
import com.ebos.dashboard.data.db.entity.TenantEntity;
import com.ebos.dashboard.network.ApiErrors;
import com.ebos.dashboard.network.MobileApi;
import com.ebos.dashboard.network.RetrofitTokenRefresher;
import com.ebos.dashboard.network.dto.AuthDtos;
import com.ebos.dashboard.network.dto.SessionDto;
import com.ebos.dashboard.work.SyncScheduler;

import java.io.IOException;

import retrofit2.Response;

/**
 * Sign-in, sign-out and session upkeep. All methods block: call them from a background thread.
 */
public class AuthRepository {

    /** After this long without reaching the server the app asks the user to reconnect and sign in again. */
    public static final long MAX_OFFLINE_MS = 30L * 24 * 60 * 60 * 1000;

    public enum LoginStatus { SUCCESS, INVALID_CREDENTIALS, ACCOUNT_DISABLED, RATE_LIMITED, NETWORK, BLOCKED_PENDING_CHANGES, ERROR }

    public static final class LoginResult {
        public final LoginStatus status;
        public final String message;

        LoginResult(LoginStatus status, String message) {
            this.status = status;
            this.message = message;
        }
    }

    public enum LogoutStatus { DONE, BLOCKED_PENDING_CHANGES }

    private final EbosDatabase db;
    private final TokenStore tokens;
    private final MobileApi plainApi;
    private final MobileApi authApi;
    private final DeviceIdProvider deviceId;
    private final SyncScheduler scheduler;

    public AuthRepository(EbosDatabase db, TokenStore tokens, MobileApi plainApi, MobileApi authApi,
                          DeviceIdProvider deviceId, SyncScheduler scheduler) {
        this.db = db;
        this.tokens = tokens;
        this.plainApi = plainApi;
        this.authApi = authApi;
        this.deviceId = deviceId;
        this.scheduler = scheduler;
    }

    /** Signed in, and not offline for longer than allowed. Works without a network connection. */
    public boolean isSignedIn() {
        if (tokens.get() == null) {
            return false;
        }
        SessionEntity s = db.sessionDao().get();
        if (s == null) {
            return false;
        }
        return System.currentTimeMillis() - s.lastServerContactMs <= MAX_OFFLINE_MS;
    }

    public LoginResult login(String email, String password) {
        AuthDtos.LoginRequest req = new AuthDtos.LoginRequest();
        req.email = email == null ? "" : email.trim();
        req.password = password;
        req.deviceId = deviceId.get();
        req.deviceName = Build.MANUFACTURER + " " + Build.MODEL;
        req.appVersion = BuildConfig.VERSION_NAME;

        Response<AuthDtos.TokenResponse> r;
        try {
            r = plainApi.login(MobileApi.NO_AUTH_VALUE, req).execute();
        } catch (IOException e) {
            return new LoginResult(LoginStatus.NETWORK, "Cannot reach the server. Check your connection.");
        }
        if (!r.isSuccessful() || r.body() == null || r.body().session == null) {
            switch (r.code()) {
                case 401:
                case 400:
                    return new LoginResult(LoginStatus.INVALID_CREDENTIALS, "Incorrect email or password.");
                case 403:
                    return new LoginResult(LoginStatus.ACCOUNT_DISABLED, "This account cannot use the mobile app.");
                case 429:
                    return new LoginResult(LoginStatus.RATE_LIMITED, "Too many attempts. Please wait and try again.");
                default:
                    return new LoginResult(LoginStatus.ERROR, "Sign-in failed (HTTP " + r.code() + ").");
            }
        }

        AuthDtos.TokenResponse body = r.body();
        SessionDto s = body.session;
        long now = System.currentTimeMillis();

        // A different person or business on this phone: never mix their data with the previous one's.
        SessionEntity previous = db.sessionDao().get();
        boolean sameAccount = previous != null
                && previous.userId.equals(s.userId) && previous.tenantId.equals(s.tenantId);
        if (previous != null && !sameAccount) {
            if (db.outboxDao().pendingCount(previous.tenantId) > 0) {
                revokeQuietly(body.refreshToken);
                return new LoginResult(LoginStatus.BLOCKED_PENDING_CHANGES,
                        "The previous account has changes that have not been sent yet. Sign in with it first.");
            }
            db.clearAllTables();
        }

        tokens.save(RetrofitTokenRefresher.toTokens(body, now));
        saveSession(s, previous != null && sameAccount ? previous.selectedBranchId : null, now, now);
        scheduler.startPeriodic();
        scheduler.requestSync();
        return new LoginResult(LoginStatus.SUCCESS, null);
    }

    /** Permissions, widget restrictions and licence state can change on the server at any time. Best effort. */
    public void refreshSession() {
        try {
            Response<SessionDto> r = authApi.me().execute();
            SessionEntity cur = db.sessionDao().get();
            if (r.isSuccessful() && r.body() != null && cur != null && cur.tenantId.equals(r.body().tenantId)) {
                saveSession(r.body(), cur.selectedBranchId, cur.signedInAtMs, System.currentTimeMillis());
            }
        } catch (IOException ignored) {
            // offline: keep what we have
        }
    }

    public LogoutStatus logout(boolean force) {
        SessionEntity s = db.sessionDao().get();
        if (!force && s != null && db.outboxDao().pendingCount(s.tenantId) > 0) {
            return LogoutStatus.BLOCKED_PENDING_CHANGES;
        }
        Tokens t = tokens.get();
        if (t != null) {
            revokeQuietly(t.refreshToken);
        }
        wipeEverything();
        return LogoutStatus.DONE;
    }

    /**
     * Called when the server ended the session. Disabled account/business: remove all local data.
     * Merely expired or revoked: keep the data (it may hold unsent changes) but it stays hidden until the
     * same user signs in again.
     */
    public void handleSessionEnded(boolean accountDisabled) {
        tokens.clear();
        scheduler.cancelAll();
        if (accountDisabled) {
            db.clearAllTables();
        }
    }

    public void saveSelectedBranch(String branchId) {
        db.sessionDao().selectBranch(branchId);
    }

    private void wipeEverything() {
        tokens.clear();
        scheduler.cancelAll();
        db.clearAllTables();
    }

    private void revokeQuietly(String refreshToken) {
        try {
            AuthDtos.LogoutRequest req = new AuthDtos.LogoutRequest();
            req.refreshToken = refreshToken;
            plainApi.logout(MobileApi.NO_AUTH_VALUE, req).execute();
        } catch (IOException ignored) {
            // The server will expire the token on its own.
        }
    }

    private void saveSession(SessionDto s, String selectedBranchId, long signedInAt, long lastContact) {
        SessionEntity e = new SessionEntity();
        e.userId = s.userId;
        e.tenantId = s.tenantId;
        e.email = s.email;
        e.displayName = s.displayName;
        e.role = s.role;
        e.tenantName = s.tenantName;
        e.dashboardEnabled = s.dashboardEnabled;
        if (s.permissions != null) {
            e.permDashboard = s.permissions.dashboard;
            e.permCashBank = s.permissions.cashbank;
            e.permInventory = s.permissions.inventory;
            e.permSalesHistory = s.permissions.salesHistory;
            e.permReports = s.permissions.reports;
            e.permSubscriptions = s.permissions.subscriptions;
        }
        e.allowedWidgets = s.widgets == null ? null : String.join(",", s.widgets);
        e.entitlementState = s.entitlementState;
        e.selectedBranchId = selectedBranchId;
        e.signedInAtMs = signedInAt;
        e.lastServerContactMs = lastContact;

        TenantEntity t = new TenantEntity();
        t.id = s.tenantId;
        t.name = s.tenantName;

        db.runInTransaction(() -> {
            db.tenantDao().save(t);
            db.tenantDao().deleteOthers(s.tenantId);
            db.sessionDao().save(e);
        });
    }
}
