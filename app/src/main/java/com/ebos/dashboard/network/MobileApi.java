package com.ebos.dashboard.network;

import com.ebos.dashboard.network.dto.AuthDtos;
import com.ebos.dashboard.network.dto.SessionDto;
import com.ebos.dashboard.network.dto.SyncDtos;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Query;

/**
 * Mobile API v1. These endpoints are PROPOSED (they do not exist in dashboard-server yet);
 * see docs/MOBILE_API_V1.md for the contract the server must implement.
 */
public interface MobileApi {

    /** Value sent with the no-auth marker header (the interceptor removes the header before sending). */
    String NO_AUTH_VALUE = "1";

    @POST("api/mobile/v1/auth/login")
    Call<AuthDtos.TokenResponse> login(@Header(AuthInterceptor.NO_AUTH_HEADER) String noAuth,
                                       @Body AuthDtos.LoginRequest body);

    @POST("api/mobile/v1/auth/refresh")
    Call<AuthDtos.TokenResponse> refresh(@Header(AuthInterceptor.NO_AUTH_HEADER) String noAuth,
                                         @Body AuthDtos.RefreshRequest body);

    @POST("api/mobile/v1/auth/logout")
    Call<Void> logout(@Header(AuthInterceptor.NO_AUTH_HEADER) String noAuth,
                      @Body AuthDtos.LogoutRequest body);

    @GET("api/mobile/v1/me")
    Call<SessionDto> me();

    @GET("api/mobile/v1/sync/pull")
    Call<SyncDtos.PullResponse> pull(@Query("cursor") String cursor,
                                     @Query("limit") int limit,
                                     @Query("entities") String entitiesCsv);

    @POST("api/mobile/v1/sync/push")
    Call<SyncDtos.PushResponse> push(@Body SyncDtos.PushRequest body);
}
