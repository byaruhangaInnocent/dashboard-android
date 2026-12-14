package com.ebos.dashboard.network;

import com.ebos.dashboard.auth.SessionListener;
import com.ebos.dashboard.auth.TokenRefresher;
import com.ebos.dashboard.auth.TokenStore;
import com.ebos.dashboard.auth.Tokens;

import java.io.IOException;

import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;

/**
 * Handles 401 by refreshing the access token once, then retrying the request.
 *  - Concurrent 401s are serialized; whoever comes second reuses the token the first obtained.
 *    (The server rotates refresh tokens, so two simultaneous refreshes would invalidate each other.)
 *  - Network trouble during refresh is surfaced as an IOException and keeps the credentials.
 *  - A definitive refusal clears the credentials and tells the app to sign the user out.
 */
public final class TokenAuthenticator implements Authenticator {

    private final TokenStore store;
    private final TokenRefresher refresher;
    private final SessionListener listener;
    private final Object lock = new Object();

    public TokenAuthenticator(TokenStore store, TokenRefresher refresher, SessionListener listener) {
        this.store = store;
        this.refresher = refresher;
        this.listener = listener;
    }

    @Override
    public Request authenticate(Route route, Response response) throws IOException {
        if (response.request().header("Authorization") == null) {
            return null; // this request was not authenticated in the first place
        }
        if (responseCount(response) >= 2) {
            return null; // already retried with a fresh token and still refused
        }
        String usedHeader = response.request().header("Authorization");

        synchronized (lock) {
            Tokens current = store.get();
            if (current == null) {
                return null;
            }
            String currentHeader = "Bearer " + current.accessToken;
            if (!currentHeader.equals(usedHeader)) {
                // Another call already refreshed while this one was waiting.
                return response.request().newBuilder().header("Authorization", currentHeader).build();
            }
            try {
                Tokens fresh = refresher.refresh(current.refreshToken);
                store.save(fresh);
                return response.request().newBuilder()
                        .header("Authorization", "Bearer " + fresh.accessToken)
                        .build();
            } catch (TokenRefresher.RejectedException e) {
                store.clear();
                listener.onSessionEnded(e.accountDisabled);
                return null;
            }
        }
    }

    private static int responseCount(Response response) {
        int count = 1;
        while ((response = response.priorResponse()) != null) {
            count++;
        }
        return count;
    }
}
