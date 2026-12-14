package com.ebos.dashboard.network;

import com.ebos.dashboard.auth.TokenStore;
import com.ebos.dashboard.auth.Tokens;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/** Adds the bearer token. Requests marked with the no-auth header (login/refresh) are left alone. */
public final class AuthInterceptor implements Interceptor {

    public static final String NO_AUTH_HEADER = "X-No-Auth";

    private final TokenStore tokens;

    public AuthInterceptor(TokenStore tokens) {
        this.tokens = tokens;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();
        if (original.header(NO_AUTH_HEADER) != null) {
            return chain.proceed(original.newBuilder().removeHeader(NO_AUTH_HEADER).build());
        }
        Tokens t = tokens.get();
        if (t == null) {
            return chain.proceed(original);
        }
        return chain.proceed(original.newBuilder()
                .header("Authorization", "Bearer " + t.accessToken)
                .build());
    }
}
