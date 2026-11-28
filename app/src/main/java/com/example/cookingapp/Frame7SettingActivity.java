package com.example.cookingapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

public class Frame7SettingActivity extends Activity {

    private ImageButton btnBack;
    private ImageButton btnGear;
    private LinearLayout btnProfile;
    private LinearLayout btnActivity;
    private LinearLayout btnLogOut;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setting);

        if (!SessionManager.requireAuthenticated(this)) return;
        initViews();
        setupEvents();
    }

    private int accountRequest;
    @Override protected void onResume() {
        super.onResume();
        if (!isFinishing() && SessionManager.requireAuthenticated(this)) loadAccount();
    }
    private void loadAccount() {
        int request = ++accountRequest;
        String token = SessionManager.getAccessToken(this);
        android.widget.TextView subtitle = findViewById(R.id.tvSubtitle);
        subtitle.setText(R.string.ui_dang_tai_tai_khoan);
        subtitle.setOnClickListener(v -> loadAccount());
        ProfileRepository.getInstance(this).getProfile(new ProfileRepository.ApiCallback<Profile>() {
            @Override public void onSuccess(Profile profile) {
                if (isFinishing() || isDestroyed() || request != accountRequest || !java.util.Objects.equals(token, SessionManager.getAccessToken(Frame7SettingActivity.this))) return;
                UiText.set(subtitle, R.string.ui_quan_ly_tai_khoan_cua_1_s, ProfileActivitySupport.valueOrFallback(profile.getFullName(), profile.getUsername()));
            }
            @Override public void onError(ProfileRepository.ApiError error) {
                if (isFinishing() || isDestroyed() || request != accountRequest) return;
                subtitle.setText(R.string.ui_khong_tai_duoc_tai_khoan_cham_de_thu_lai);
                ProfileActivitySupport.handleError(Frame7SettingActivity.this, error);
            }
        });
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnGear = findViewById(R.id.btnGear);
        btnProfile = findViewById(R.id.btnProfile);
        btnActivity = findViewById(R.id.btnActivity);
        btnLogOut = findViewById(R.id.btnLogOut);
    }

    private void setupEvents() {
        // Nút Back -> Quay về ManHinhChinhActivity ngay lập tức trong 1 lần bấm
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnGear != null) {
            btnGear.setContentDescription("Tải lại thông tin tài khoản");
            btnGear.setOnClickListener(v -> loadAccount());
        }

        // Bấm "Hồ sơ của tôi" -> Chuyển sang activity_profile_details.xml (Frame15ProfileDetails)
        if (btnProfile != null) {
            btnProfile.setOnClickListener(v ->
                    startActivity(new Intent(this, Frame15ProfileDetails.class))
            );
        }

        if (btnActivity != null) {
            btnActivity.setOnClickListener(v ->
                    startActivity(new Intent(this, Frame10Myactivity.class))
            );
        }

        if (btnLogOut != null) {
            btnLogOut.setOnClickListener(v -> showLogoutConfirmationDialog());
        }
    }

    private void showLogoutConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất khỏi ứng dụng?")
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    AuthSessionHelper.logout(this);
                    Toast.makeText(this, "Đã đăng xuất thành công", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
