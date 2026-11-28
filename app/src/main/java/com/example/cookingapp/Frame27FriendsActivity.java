package com.example.cookingapp;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class Frame27FriendsActivity extends BaseFrameActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        bindContent(R.layout.activity_frame_27_friends);
        addHeader("Kết nối", "Bạn bè", "", "");
        if (!SessionManager.requireAuthenticated(this)) return;
        LinearLayout list = card();
        content.addView(list);
        ApiClient.getAuthenticatedClient(this).create(ApiService.class).getFriends()
                .enqueue(new Callback<List<ApiService.FriendItem>>() {
                    @Override public void onResponse(Call<List<ApiService.FriendItem>> call, Response<List<ApiService.FriendItem>> response) {
                        if (isFinishing() || isDestroyed()) return;
                        if (response.code() == 401) { SessionManager.redirectToLogin(Frame27FriendsActivity.this); return; }
                        if (!response.isSuccessful() || response.body() == null) {
                            Toast.makeText(Frame27FriendsActivity.this, "Không tải được bạn bè", Toast.LENGTH_LONG).show();
                            return;
                        }
                        if (response.body().isEmpty()) {
                            TextView empty = new TextView(Frame27FriendsActivity.this);
                            empty.setText(R.string.ui_chua_co_ban_be);
                            list.addView(empty);
                        }
                        for (ApiService.FriendItem friend : response.body()) {
                            TextView row = new TextView(Frame27FriendsActivity.this);
                            row.setText(ProfileActivitySupport.valueOrFallback(friend.full_name, friend.username));
                            row.setPadding(16, 24, 16, 24);
                            list.addView(row);
                            row.setOnClickListener(v -> {
                                if (friend.id > 0) startActivity(Frame25MyProfileActivity.createIntent(Frame27FriendsActivity.this, friend.id));
                            });
                        }
                    }
                    @Override public void onFailure(Call<List<ApiService.FriendItem>> call, Throwable error) {
                        if (!isFinishing() && !isDestroyed()) Toast.makeText(Frame27FriendsActivity.this, "Không tải được bạn bè", Toast.LENGTH_LONG).show();
                    }
                });
    }
}
