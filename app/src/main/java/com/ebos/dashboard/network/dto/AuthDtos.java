package com.ebos.dashboard.network.dto;

import com.google.gson.annotations.SerializedName;

/** Request/response bodies of the mobile authentication endpoints (API v1). */
public final class AuthDtos {
    private AuthDtos() { }

    public static class LoginRequest {
        @SerializedName("email") public String email;
        @SerializedName("password") public String password;
        @SerializedName("deviceId") public String deviceId;
        @SerializedName("deviceName") public String deviceName;
        @SerializedName("appVersion") public String appVersion;
        @SerializedName("platform") public String platform = "android";
    }

    public static class RefreshRequest {
        @SerializedName("refreshToken") public String refreshToken;
        @SerializedName("deviceId") public String deviceId;
    }

    public static class LogoutRequest {
        @SerializedName("refreshToken") public String refreshToken;
    }

    public static class TokenResponse {
        @SerializedName("accessToken") public String accessToken;
        @SerializedName("accessExpiresInSeconds") public long accessExpiresInSeconds;
        @SerializedName("refreshToken") public String refreshToken;
        @SerializedName("refreshExpiresInSeconds") public long refreshExpiresInSeconds;
        /** Present on login; may be omitted on refresh. */
        @SerializedName("session") public SessionDto session;
    }

    /** Standard error body: {"error":"account_disabled","message":"..."} */
    public static class ErrorBody {
        @SerializedName("error") public String error;
        @SerializedName("message") public String message;
    }
}
