package com.mywallet.network;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

public interface MyWalletApiService {

    @POST("auth/register")
    Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> register(@Body ApiModels.RegisterRequest request);

    @POST("auth/login")
    Call<ApiModels.ApiResponse<ApiModels.AuthPayload>> login(@Body ApiModels.LoginRequest request);

    @GET("users/me")
    Call<ApiModels.ApiResponse<ApiModels.UserDto>> getMe();

    @PUT("users/me/onboarding")
    Call<ApiModels.ApiResponse<ApiModels.UserDto>> updateOnboarding(@Body ApiModels.OnboardingRequest request);

    @POST("users/me/avatar")
    Call<ApiModels.ApiResponse<ApiModels.UserDto>> uploadAvatar(@Body ApiModels.AvatarUpdateRequest request);

    @GET("transactions")
    Call<ApiModels.ApiResponse<List<ApiModels.TxSyncDto>>> getTransactions();

    @POST("transactions")
    Call<ApiModels.ApiResponse<ApiModels.TxSyncDto>> upsertTransaction(@Body ApiModels.TxSyncDto tx);

    @POST("transactions/batch-sync")
    Call<ApiModels.ApiResponse<List<ApiModels.TxSyncDto>>> batchSyncTransactions(@Body ApiModels.BatchSyncRequest request);

    @DELETE("transactions/{clientUuid}")
    Call<ApiModels.ApiResponse<Object>> deleteTransaction(@Path("clientUuid") String clientUuid);

    @GET("wallets")
    Call<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> getWallets();

    @POST("wallets")
    Call<ApiModels.ApiResponse<ApiModels.WalletDto>> createWallet(@Body ApiModels.CreateWalletRequest request);

    @POST("wallets/transfer")
    Call<ApiModels.ApiResponse<List<ApiModels.WalletDto>>> transferWallets(@Body ApiModels.TransferRequest request);

    @GET("budgets")
    Call<ApiModels.ApiResponse<List<ApiModels.BudgetDto>>> getBudgets();

    @POST("budgets")
    Call<ApiModels.ApiResponse<ApiModels.BudgetDto>> upsertBudget(@Body ApiModels.UpsertBudgetRequest request);

    @DELETE("budgets/{id}")
    Call<ApiModels.ApiResponse<Object>> deleteBudget(@Path("id") long id);

    @PUT("users/me/password")
    Call<ApiModels.ApiResponse<Object>> changePassword(@Body ApiModels.PasswordChangeRequest request);

    @GET("notifications")
    Call<ApiModels.ApiResponse<List<ApiModels.NotificationDto>>> getNotifications();

    @PUT("notifications/{id}/read")
    Call<ApiModels.ApiResponse<Object>> markNotificationRead(@Path("id") long id);

    @GET("reviews/mine")
    Call<ApiModels.ApiResponse<List<ApiModels.ReviewDto>>> getMyReviews();

    @POST("reviews")
    Call<ApiModels.ApiResponse<ApiModels.ReviewDto>> createReview(@Body ApiModels.CreateReviewRequest request);

    // Admin Endpoints (Requires ROLE_ADMIN)
    @GET("admin/overview")
    Call<ApiModels.ApiResponse<ApiModels.AdminOverviewDto>> adminOverview();

    @GET("admin/connections")
    Call<ApiModels.ApiResponse<List<ApiModels.ClientConnectionDto>>> adminConnections();

    @POST("admin/connections/{id}/kick")
    Call<ApiModels.ApiResponse<Object>> adminKickConnection(@Path("id") String connectionId);

    @GET("admin/users")
    Call<ApiModels.ApiResponse<List<ApiModels.AdminUserDto>>> adminUsers();

    @POST("admin/users")
    Call<ApiModels.ApiResponse<Object>> adminCreateUser(@Body ApiModels.AdminCreateUserRequest request);

    @PUT("admin/users/{id}/status")
    Call<ApiModels.ApiResponse<Object>> adminUpdateStatus(@Path("id") long id, @Body ApiModels.AdminStatusRequest request);

    @PUT("admin/users/{id}/role")
    Call<ApiModels.ApiResponse<Object>> adminUpdateRole(@Path("id") long id, @Body ApiModels.AdminRoleRequest request);

    @POST("admin/users/{id}/notify")
    Call<ApiModels.ApiResponse<Object>> adminNotifyUser(@Path("id") long id, @Body ApiModels.AdminNotifyRequest request);

    @DELETE("admin/users/{id}")
    Call<ApiModels.ApiResponse<Object>> adminDeleteUser(@Path("id") long id);

    @GET("admin/categories")
    Call<ApiModels.ApiResponse<List<ApiModels.AdminCategoryDto>>> adminCategories();

    @POST("admin/categories")
    Call<ApiModels.ApiResponse<ApiModels.AdminCategoryDto>> adminCreateCategory(@Body ApiModels.AdminCategoryUpsertRequest request);

    @PUT("admin/categories/{id}")
    Call<ApiModels.ApiResponse<ApiModels.AdminCategoryDto>> adminUpdateCategory(@Path("id") long id, @Body ApiModels.AdminCategoryUpsertRequest request);

    @DELETE("admin/categories/{id}")
    Call<ApiModels.ApiResponse<Object>> adminDeleteCategory(@Path("id") long id);

    @GET("admin/logs")
    Call<ApiModels.ApiResponse<List<ApiModels.ServerLogEntryDto>>> adminLogs();

    @DELETE("admin/logs")
    Call<ApiModels.ApiResponse<Object>> adminClearLogs();
}
