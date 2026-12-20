package ru.mirea.farmermarket.android.net;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Headers;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import ru.mirea.farmermarket.android.model.ApiModels;

/**
 * Retrofit-контракт REST API «Фермерского рынка» из КР3.
 *
 * <p>Все endpoint-методы собраны в одном интерфейсе, чтобы контракт Android-клиента
 * было проще сверять со Swagger/OpenAPI backend.</p>
 */
public interface FarmerMarketApi {
    @POST("auth/login")
    Call<ApiModels.AuthResponse> login(@Body ApiModels.LoginRequest request);

    @POST("auth/refresh")
    Call<ApiModels.AuthResponse> refresh(@Body ApiModels.RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logout(@Body ApiModels.RefreshRequest request);

    @POST("auth/change-password")
    Call<Void> changePassword(@Body ApiModels.ChangePasswordRequest request);

    @POST("auth/change-initial-password")
    Call<Void> changeInitialPassword(@Body ApiModels.InitialPasswordChangeRequest request);

    @GET("auth/me")
    Call<ApiModels.CurrentUser> me();

    @GET("analytics/summary")
    Call<ApiModels.Analytics> analytics();

    @GET("orders")
    Call<ApiModels.PageResponse<ApiModels.Order>> orders(
            @Query("q") String query,
            @Query("page") int page,
            @Query("size") int size,
            @Query("sort") String sort
    );

    @GET("orders/{id}")
    Call<ApiModels.Order> order(@Path("id") String id);

    @POST("orders")
    Call<ApiModels.Order> createOrder(@Body ApiModels.OrderRequest request);

    @PUT("orders/{id}")
    Call<ApiModels.Order> updateOrder(@Path("id") String id,
                                      @Body ApiModels.OrderRequest request);

    @DELETE("orders/{id}")
    Call<ApiModels.Order> archiveOrder(@Path("id") String id);

    @POST("orders/{id}/restore")
    Call<ApiModels.Order> restoreOrder(@Path("id") String id);

    @Headers("X-Confirm-Delete: PERMANENTLY_DELETE")
    @DELETE("orders/{id}/permanent")
    Call<Void> permanentDeleteOrder(@Path("id") String id);

    @POST("orders/bulk")
    Call<ApiModels.BulkResult> bulk(@Body ApiModels.BulkRequest request);

    @GET("orders/export")
    Call<ResponseBody> exportOrders(@Query("q") String query);

    @Multipart
    @POST("orders/import/preview")
    Call<ApiModels.ImportPreview> previewImport(
            @Query("mode") ApiModels.ImportMode mode,
            @Part MultipartBody.Part file
    );

    @Multipart
    @POST("orders/import/apply")
    Call<ApiModels.ImportResult> applyImport(
            @Query("mode") ApiModels.ImportMode mode,
            @Part MultipartBody.Part file
    );

    @GET("orders/{orderId}/notes")
    Call<List<ApiModels.Note>> notes(@Path("orderId") String orderId);

    @POST("orders/{orderId}/notes")
    Call<ApiModels.Note> createNote(@Path("orderId") String orderId,
                                    @Body ApiModels.NoteRequest request);

    @PUT("orders/{orderId}/notes/{noteId}")
    Call<ApiModels.Note> updateNote(@Path("orderId") String orderId,
                                    @Path("noteId") String noteId,
                                    @Body ApiModels.NoteRequest request);

    @DELETE("orders/{orderId}/notes/{noteId}")
    Call<Void> deleteNote(@Path("orderId") String orderId,
                          @Path("noteId") String noteId);

    @GET("customers")
    Call<List<ApiModels.Customer>> customers(@Query("activeOnly") boolean activeOnly);

    @POST("customers")
    Call<ApiModels.Customer> createCustomer(@Body ApiModels.CustomerRequest request);

    @PUT("customers/{id}")
    Call<ApiModels.Customer> updateCustomer(@Path("id") String id,
                                            @Body ApiModels.CustomerRequest request);

    @PATCH("customers/{id}/active")
    Call<ApiModels.Customer> setCustomerActive(@Path("id") String id,
                                               @Query("active") boolean active,
                                               @Query("version") long version);

    @GET("admin/users")
    Call<ApiModels.PageResponse<ApiModels.User>> users(@Query("page") int page,
                                                        @Query("size") int size,
                                                        @Query("sort") String sort);

    @POST("admin/users")
    Call<ApiModels.User> createUser(@Body ApiModels.CreateUserRequest request);

    @PUT("admin/users/{id}")
    Call<ApiModels.User> updateUser(@Path("id") String id,
                                    @Body ApiModels.UpdateUserRequest request);

    @POST("admin/users/{id}/reset-password")
    Call<Void> resetUserPassword(@Path("id") String id,
                                 @Body ApiModels.ResetPasswordRequest request);

    @GET("admin/audit")
    Call<ApiModels.PageResponse<ApiModels.Audit>> audit(@Query("q") String query,
                                                         @Query("page") int page,
                                                         @Query("size") int size,
                                                         @Query("sort") String sort);
}
