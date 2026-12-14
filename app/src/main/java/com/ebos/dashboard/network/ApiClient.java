package com.ebos.dashboard.network;

import com.ebos.dashboard.BuildConfig;
import com.ebos.dashboard.auth.SessionListener;
import com.ebos.dashboard.auth.TokenRefresher;
import com.ebos.dashboard.auth.TokenStore;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Builds the Retrofit clients. Two are needed so token refresh cannot recurse into itself. */
public final class ApiClient {
    private ApiClient() { }

    /** Base URL must be https (debug builds may use the emulator's http alias). */
    public static String baseUrl() {
        String url = BuildConfig.API_BASE_URL;
        if (url == null || url.isEmpty()) {
            throw new IllegalStateException(
                    "No server URL configured. Set ebosReleaseApiBaseUrl (https://.../) for release builds.");
        }
        if (!url.startsWith("https://") && !BuildConfig.DEBUG) {
            throw new IllegalStateException("Release builds only talk to the server over HTTPS");
        }
        return url.endsWith("/") ? url : url + "/";
    }

    /** No authentication, no authenticator. Used for login and for the refresh call itself. */
    public static MobileApi createPlain() {
        return retrofit(baseClient().build()).create(MobileApi.class);
    }

    /** Authenticated client: bearer token + automatic refresh on 401. */
    public static MobileApi createAuthenticated(TokenStore store, TokenRefresher refresher, SessionListener listener) {
        OkHttpClient client = baseClient()
                .addInterceptor(new AuthInterceptor(store))
                .authenticator(new TokenAuthenticator(store, refresher, listener))
                .build();
        return retrofit(client).create(MobileApi.class);
    }

    private static OkHttpClient.Builder baseClient() {
        OkHttpClient.Builder b = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(45, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true);
        // Request/response bodies carry business data and credentials, so no body logging, ever.
        return b;
    }

    private static Retrofit retrofit(OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(baseUrl())
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }
}
