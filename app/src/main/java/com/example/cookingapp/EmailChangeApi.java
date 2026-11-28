package com.example.cookingapp;

import android.content.Context;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class EmailChangeApi {
    private EmailChangeApi() { }
    public interface Listener {
        void success(EmailChangeModels.Flow flow);
        void error(String message);
    }
    public static ApiService service(Context context) {
        return ApiClient.getAuthenticatedClient(context).create(ApiService.class);
    }
    public static void send(Call<EmailChangeModels.Flow> call, Listener listener) {
        call.enqueue(new Callback<EmailChangeModels.Flow>() {
            @Override public void onResponse(Call<EmailChangeModels.Flow> ignored, Response<EmailChangeModels.Flow> response) {
                if (response.isSuccessful() && response.body() != null) listener.success(response.body());
                else listener.error(ApiErrorUtils.message(response, "Không thể xử lý yêu cầu đổi email"));
            }
            @Override public void onFailure(Call<EmailChangeModels.Flow> ignored, Throwable error) {
                listener.error("Không thể kết nối máy chủ. Vui lòng thử lại.");
            }
        });
    }
    public static void cancel(Context context, String flow) {
        service(context).cancelEmailChange(flow).enqueue(new Callback<Void>() {
            @Override public void onResponse(Call<Void> call, Response<Void> response) { }
            @Override public void onFailure(Call<Void> call, Throwable error) { }
        });
    }
}
