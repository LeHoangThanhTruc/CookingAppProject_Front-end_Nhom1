package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.LinearLayout;

public class Frame10Myactivity extends Activity {

    private ImageButton btnBack;
    private ImageButton btnEditHeader;
    private LinearLayout btnSavedRecipes;
    private LinearLayout btnCookingCalendar;
    private LinearLayout btnFavoriteRecipes;
    private int profileRequest;
    private final java.util.List<retrofit2.Call<?>> requests = new java.util.ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_myactivity);

        initViews();
        setupEvents();
        SessionManager.requireAuthenticated(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (isFinishing() || !SessionManager.requireAuthenticated(this)) return;
        loadProfile();
    }

    private boolean current(int request, String token) {
        return !isFinishing() && !isDestroyed() && request == profileRequest
                && java.util.Objects.equals(token, SessionManager.getAccessToken(this));
    }
    private void loadProfile() {
        for (retrofit2.Call<?> call : requests) call.cancel();
        requests.clear();
        final int request = ++profileRequest;
        String token = SessionManager.getAccessToken(this);
        int[] remaining = {5};
        boolean[] failed = {false};
        android.widget.TextView subtitle = findViewById(R.id.tvSubtitle);
        subtitle.setText(R.string.ui_dang_cap_nhat_hoat_dong);
        subtitle.setOnClickListener(v -> loadProfile());
        ((android.widget.TextView)findViewById(R.id.tvUserName)).setText(R.string.ui_dang_tai_ho_so_2);
        ProfileImageLoader.load(findViewById(R.id.ivUserAvatar), null);
        for (int id : new int[]{R.id.tvSavedSubtitle,R.id.tvCalendarSubtitle,R.id.tvFavoriteSubtitle,R.id.tvReviewedSubtitle})
            ((android.widget.TextView)findViewById(id)).setText(R.string.ui_dang_tai);
        java.util.function.Consumer<Boolean> completed = ok -> {
            if (!current(request, token)) return;
            failed[0] |= !ok;
            if (--remaining[0] == 0) subtitle.setText(failed[0] ? "Chưa tải đủ dữ liệu. Chạm để thử lại." : "Theo dõi hành trình vào bếp");
        };
        ProfileRepository.getInstance(this).getProfile(new ProfileRepository.ApiCallback<Profile>() {
            @Override public void onSuccess(Profile profile) {
                if (!current(request, token)) return;
                ((android.widget.TextView)findViewById(R.id.tvUserName)).setText(ProfileActivitySupport.valueOrFallback(profile.getUsername(), profile.getFullName()));
                ProfileImageLoader.load(findViewById(R.id.ivUserAvatar), profile.getAvatarUrl());
                completed.accept(true);
            }
            @Override public void onError(ProfileRepository.ApiError error) {
                if (!current(request, token)) return;
                ((android.widget.TextView)findViewById(R.id.tvUserName)).setText(R.string.ui_chua_tai_duoc_ho_so);
                completed.accept(false);
                ProfileActivitySupport.handleError(Frame10Myactivity.this, error);
            }
        });
        ApiService api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        count(api.getCatalogSavedRecipes(), R.id.tvSavedSubtitle, " công thức đã lưu", request, token, completed);
        count(api.getCatalogFavoriteRecipes(), R.id.tvFavoriteSubtitle, " công thức yêu thích", request, token, completed);
        count(api.getCatalogMyReviews(), R.id.tvReviewedSubtitle, " công thức đã đánh giá", request, token, completed);
        java.util.Calendar week = ScheduleDates.week(ScheduleDates.day(ScheduleDates.now()));
        count(api.getCatalogSchedule(ScheduleDates.day(week), ScheduleDates.day(ScheduleDates.add(week, 6))), R.id.tvCalendarSubtitle,
                " buổi đã lên lịch trong tuần này", request, token, completed);
    }
    private <T> void count(retrofit2.Call<java.util.List<T>> call, int view, String label, int request, String token,
                           java.util.function.Consumer<Boolean> completed) {
        requests.add(call);
        call.enqueue(new retrofit2.Callback<java.util.List<T>>() {
            @Override public void onResponse(retrofit2.Call<java.util.List<T>> ignored, retrofit2.Response<java.util.List<T>> response) {
                if (!current(request, token)) return;
                boolean ok = response.isSuccessful() && response.body() != null;
                if (ok) UiText.set(((android.widget.TextView)findViewById(view)), R.string.ui_1_s_2_s, response.body().size(), label);
                else ((android.widget.TextView)findViewById(view)).setText(R.string.ui_khong_tai_duoc_du_lieu);
                completed.accept(ok);
            }
            @Override public void onFailure(retrofit2.Call<java.util.List<T>> ignored, Throwable error) {
                if (!current(request, token) || call.isCanceled()) return;
                ((android.widget.TextView)findViewById(view)).setText(R.string.ui_khong_the_ket_noi_may_chu);
                completed.accept(false);
            }
        });
    }
    @Override protected void onDestroy() {
        profileRequest++;
        for (retrofit2.Call<?> call : requests) call.cancel();
        super.onDestroy();
    }

    private void initViews() {
        findViewById(R.id.btnReviewedRecipes).setOnClickListener(v -> startActivity(new Intent(this, Frame11Dadanhgia.class)));
        btnBack = findViewById(R.id.btnBack);
        btnEditHeader = findViewById(R.id.btnEditHeader);
        btnSavedRecipes = findViewById(R.id.btnSavedRecipes);
        btnCookingCalendar = findViewById(R.id.btnCookingCalendar);
        btnFavoriteRecipes = findViewById(R.id.btnFavoriteRecipes);
    }

    private void setupEvents() {
        // Nút Quay về -> Chuyển sang ManHinhChinhActivity
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnEditHeader != null) {
            btnEditHeader.setOnClickListener(v -> startActivity(new Intent(this, Frame15ProfileDetails.class)));
        }

        if (btnSavedRecipes != null) {
            btnSavedRecipes.setOnClickListener(v ->
                    startActivity(new Intent(this, Frame14SavedList.class))
            );
        }

        if (btnCookingCalendar != null) {
            btnCookingCalendar.setOnClickListener(v ->
                    startActivity(new Intent(this, CatalogScheduleActivity.class))
            );
        }

        if (btnFavoriteRecipes != null) {
            btnFavoriteRecipes.setOnClickListener(v ->
                    startActivity(new Intent(this, Frame12FavoritesList.class))
            );
        }
    }
}
