package com.example.cookingapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {
    private EditText edtLoginIdentifier;
    private EditText edtPassword;
    private Button btnDangNhap;
    private View googleLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);


        // Ánh xạ View
        TextView tvRegister = findViewById(R.id.tvRegister);
        TextView tvForgotPassword = findViewById(R.id.tvForgotPassword);
        btnDangNhap = findViewById(R.id.btnDangNhap);
        edtLoginIdentifier = findViewById(R.id.edtLoginIdentifier);
        edtPassword = findViewById(R.id.edtPassword);
        ImageView iconEye = findViewById(R.id.iconEye);
        googleLogin = findViewById(R.id.btnLogInUsingGoogle);

        PasswordToggleHelper.attach(edtPassword, iconEye);

        // Chuyển sang đăng ký
        if (tvRegister != null) {
            tvRegister.setOnClickListener(v -> {
                Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
                startActivity(intent);
            });
        }

        // Quên mật khẩu
        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v -> {
                Intent intent = new Intent(LoginActivity.this, ForgotPasswordActivity.class);
                intent.putExtra("FLOW_SOURCE", "LOGIN");
                startActivity(intent);
            });
        }

        // Đăng nhập bằng tài khoản và mật khẩu
        if (btnDangNhap != null) {
            btnDangNhap.setOnClickListener(v -> login());
        }

        // Đăng nhập Google
        if (googleLogin != null) {
            googleLogin.setOnClickListener(v -> {
                setSocialButtonsEnabled(false);
                SocialLoginHelper.loginWithGoogle(
                        LoginActivity.this,
                        new SocialLoginHelper.Listener() {
                            @Override
                            public void onSuccess(AuthModels.TokenResponse response) {
                                setSocialButtonsEnabled(true);
                                handleSocialLoginSuccess(response);
                            }

                            @Override
                            public void onError(String message) {
                                setSocialButtonsEnabled(true);
                                showMessage(message);
                            }
                        }
                );
            });
        }

    }

    // ================= LOGIN THƯỜNG =================
    private void login() {
        String identifier = edtLoginIdentifier.getText().toString().trim();
        String password = edtPassword.getText().toString();

        if (identifier.isEmpty()) {
            edtLoginIdentifier.setError("Vui lòng nhập tên tài khoản hoặc email");
            edtLoginIdentifier.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            edtPassword.setError("Vui lòng nhập mật khẩu");
            edtPassword.requestFocus();
            return;
        }

        loginUser(identifier, password);
    }

    private void loginUser(String identifier, String password) {
        btnDangNhap.setEnabled(false);
        ApiService service = ApiClient.getClient().create(ApiService.class);
        service.loginUser(new ApiService.LoginRequest(identifier, password))
                .enqueue(new Callback<ApiService.AuthResponse>() {
                    @Override
                    public void onResponse(
                            Call<ApiService.AuthResponse> call,
                            Response<ApiService.AuthResponse> response
                    ) {
                        btnDangNhap.setEnabled(true);
                        ApiService.AuthResponse body = response.body();
                        if (!response.isSuccessful()
                                || body == null
                                || body.access_token == null
                                || body.access_token.isEmpty()) {
                            showMessage(ApiErrorUtils.message(response, "Đăng nhập thất bại"));
                            return;
                        }
                        SessionManager.saveAccessToken(LoginActivity.this, body.access_token);
                        goToMainScreen();
                    }

                    @Override
                    public void onFailure(Call<ApiService.AuthResponse> call, Throwable error) {
                        btnDangNhap.setEnabled(true);
                        showMessage("Không kết nối được máy chủ");
                    }
                });
    }

    // ================= SOCIAL LOGIN =================
    private void handleSocialLoginSuccess(AuthModels.TokenResponse response) {
        if (response == null || response.access_token == null || response.access_token.isEmpty()) {
            showMessage("Máy chủ không trả về access token");
            return;
        }
        SessionManager.saveAccessToken(LoginActivity.this, response.access_token);
        showMessage("Đăng nhập thành công!");
        goToMainScreen();
    }

    private void setSocialButtonsEnabled(boolean enabled) {
        if (googleLogin != null) googleLogin.setEnabled(enabled);
    }

    private void goToMainScreen() {
        Intent intent = new Intent(LoginActivity.this, ManHinhChinhActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showMessage(String message) {
        Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
    }
}
