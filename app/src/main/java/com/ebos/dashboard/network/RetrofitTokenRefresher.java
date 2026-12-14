package com.ebos.dashboard.network;

import com.ebos.dashboard.auth.TokenRefresher;
import com.ebos.dashboard.auth.Tokens;
import com.ebos.dashboard.network.dto.AuthDtos;

import java.io.IOException;

import retrofit2.Response;

public final class RetrofitTokenRefresher implements TokenRefresher {

    private final MobileApi plainApi;
    private final String deviceId;

    public RetrofitTokenRefresher(MobileApi plainApi, String deviceId) {
        this.plainApi = plainApi;
        this.deviceId = deviceId;
    }

    @Override
    public Tokens refresh(String refreshToken) throws IOException, RejectedException {
        AuthDtos.RefreshRequest req = new AuthDtos.RefreshRequest();
        req.refreshToken = refreshToken;
        req.deviceId = deviceId;
        Response<AuthDtos.TokenResponse> r = plainApi.refresh(MobileApi.NO_AUTH_VALUE, req).execute();
        if (r.isSuccessful() && r.body() != null) {
            return toTokens(r.body(), System.currentTimeMillis());
        }
        int code = r.code();
        if (code == 400 || code == 401 || code == 403) {
            throw new RejectedException("Refresh refused (" + code + ")", ApiErrors.isDisabledCode(ApiErrors.errorCode(r)));
        }
        throw new IOException("Refresh failed with HTTP " + code); // 429/5xx: transient, keep credentials
    }

    public static Tokens toTokens(AuthDtos.TokenResponse t, long nowMs) {
        return new Tokens(t.accessToken, nowMs + t.accessExpiresInSeconds * 1000L,
                t.refreshToken, nowMs + t.refreshExpiresInSeconds * 1000L);
    }
}
