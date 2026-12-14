package com.ebos.dashboard.network;

import com.ebos.dashboard.network.dto.AuthDtos;
import com.ebos.dashboard.sync.SyncApiException;
import com.google.gson.Gson;

import java.io.IOException;

import retrofit2.Response;

/** Turns HTTP/transport failures into the engine's vocabulary. */
public final class ApiErrors {
    private ApiErrors() { }

    private static final Gson GSON = new Gson();

    /** Error codes the server uses when the account, business or device can no longer be used. */
    public static boolean isDisabledCode(String code) {
        return "account_disabled".equals(code) || "tenant_removed".equals(code)
                || "device_revoked".equals(code) || "dashboard_disabled".equals(code);
    }

    public static String errorCode(Response<?> response) {
        try {
            if (response.errorBody() == null) {
                return null;
            }
            AuthDtos.ErrorBody body = GSON.fromJson(response.errorBody().charStream(), AuthDtos.ErrorBody.class);
            return body == null ? null : body.error;
        } catch (Exception e) {
            return null;
        }
    }

    public static String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() == null) {
                return null;
            }
            AuthDtos.ErrorBody body = GSON.fromJson(response.errorBody().charStream(), AuthDtos.ErrorBody.class);
            return body == null ? null : body.message;
        } catch (Exception e) {
            return null;
        }
    }

    public static SyncApiException fromResponse(Response<?> response) {
        int code = response.code();
        String errorCode = errorCode(response);
        String message = errorMessage(response);
        if (message == null) {
            message = "HTTP " + code;
        }
        if (code == 401) {
            return new SyncApiException(SyncApiException.Kind.UNAUTHORIZED, code, 0, message, null);
        }
        if (code == 403) {
            return new SyncApiException(isDisabledCode(errorCode)
                    ? SyncApiException.Kind.ACCOUNT_DISABLED : SyncApiException.Kind.FORBIDDEN, code, 0, message, null);
        }
        if (code == 429) {
            long retryAfter = 0;
            try {
                String h = response.headers().get("Retry-After");
                if (h != null) {
                    retryAfter = Long.parseLong(h.trim());
                }
            } catch (NumberFormatException ignored) {
                // keep 0
            }
            return new SyncApiException(SyncApiException.Kind.RATE_LIMITED, code, retryAfter, message, null);
        }
        if (code >= 500) {
            return new SyncApiException(SyncApiException.Kind.SERVER, code, 0, message, null);
        }
        return new SyncApiException(SyncApiException.Kind.PROTOCOL, code, 0, message, null);
    }

    public static SyncApiException fromIo(IOException e) {
        return new SyncApiException(SyncApiException.Kind.NETWORK, 0, 0,
                e.getMessage() == null ? "Network error" : e.getMessage(), e);
    }
}
