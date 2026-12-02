
package com.example.cookingapp;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class Frame26BioActivity extends AppCompatActivity {

    private static final int MAX_BIO_LENGTH = 500;

    private ImageView btnBack;
    private RelativeLayout btnSubmit;

    private EditText edtBio;
    private TextView tvBioCount;
    private TextView tvSubmit;

    private ProfileRepository profileRepository;
    private ApiService apiService;

    private Call<Profile> updateBioCall;

    private boolean isSubmitting = false;
    private boolean profileLoaded = false;

    private String sessionToken;

    // ==================================================
    // 1. KHỞI TẠO ACTIVITY
    // ==================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_frame_26_bio);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        sessionToken = SessionManager.getAccessToken(this);

        profileRepository = ProfileRepository.getInstance(this);

        apiService = ApiClient.getAuthenticatedClient(this)
                .create(ApiService.class);

        initViews();
        setupEvents();
        loadProfile();
    }

    // ==================================================
    // 2. ÁNH XẠ GIAO DIỆN
    // ==================================================

    private void initViews() {

        btnBack = findViewById(R.id.btnBack);
        btnSubmit = findViewById(R.id.btnSubmit);

        edtBio = findViewById(R.id.edtBio);
        tvBioCount = findViewById(R.id.tvBioCount);
        tvSubmit = findViewById(R.id.tvSubmit);

        updateBioCount();
    }

    // ==================================================
    // 3. XỬ LÝ SỰ KIỆN
    // ==================================================

    private void setupEvents() {

        btnBack.setOnClickListener(v -> {

            if (isSubmitting) {
                showToast("Vui lòng chờ cập nhật hoàn tất");
                return;
            }

            finish();
        });

        btnSubmit.setOnClickListener(v -> submitBio());

        edtBio.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after
            ) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count
            ) {
                updateBioCount();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    // ==================================================
    // 4. BỘ ĐẾM KÝ TỰ
    // ==================================================

    private void updateBioCount() {

        int length = edtBio.getText().length();

        tvBioCount.setText(
                length + "/" + MAX_BIO_LENGTH
        );
    }

    // ==================================================
    // 5. KIỂM TRA PHIÊN ĐĂNG NHẬP
    // ==================================================

    private boolean canHandleResponse() {

        return !isFinishing()
                && !isDestroyed()
                && sessionToken != null
                && Objects.equals(
                sessionToken,
                SessionManager.getAccessToken(this)
        );
    }

    // ==================================================
    // 6. LẤY GIỚI THIỆU HIỆN TẠI
    // ==================================================

    private void loadProfile() {

        profileLoaded = false;

        setSubmitting(true);
        tvSubmit.setText("Đang tải...");

        profileRepository.getProfile(
                new ProfileRepository.ApiCallback<Profile>() {

                    @Override
                    public void onSuccess(Profile profile) {

                        if (!canHandleResponse()) {
                            return;
                        }

                        String bio = profile.getBio();

                        edtBio.setText(
                                bio != null ? bio : ""
                        );

                        updateBioCount();

                        profileLoaded = true;

                        setSubmitting(false);
                    }

                    @Override
                    public void onError(
                            ProfileRepository.ApiError error
                    ) {

                        if (!canHandleResponse()) {
                            return;
                        }

                        profileLoaded = false;

                        setSubmitting(false);

                        ProfileActivitySupport.handleError(
                                Frame26BioActivity.this,
                                error
                        );
                    }
                }
        );
    }

    // ==================================================
    // 7. CẬP NHẬT RIÊNG GIỚI THIỆU
    // ==================================================

    private void submitBio() {

        if (isSubmitting || !profileLoaded) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        if (!canHandleResponse()) {
            return;
        }

        String bio = edtBio.getText()
                .toString()
                .trim();

        if (bio.length() > MAX_BIO_LENGTH) {

            edtBio.setError(
                    "Giới thiệu không được vượt quá 500 ký tự"
            );

            edtBio.requestFocus();

            return;
        }

        // Request chỉ chứa trường bio
        UpdateBioRequest request = new UpdateBioRequest(bio);

        setSubmitting(true);

        updateBioCall = apiService.updateMyBio(request);

        updateBioCall.enqueue(new Callback<Profile>() {

            @Override
            public void onResponse(
                    Call<Profile> call,
                    Response<Profile> response
            ) {

                if (call != updateBioCall
                        || call.isCanceled()
                        || !canHandleResponse()) {
                    return;
                }

                updateBioCall = null;

                setSubmitting(false);

                if (response.isSuccessful()
                        && response.body() != null) {

                    showToast(
                            "Cập nhật giới thiệu thành công!"
                    );

                    setResult(RESULT_OK);

                    finish();

                    return;
                }

                if (response.code() == 401) {

                    SessionManager.redirectToLogin(
                            Frame26BioActivity.this
                    );

                    return;
                }

                showToast(
                        ApiErrorUtils.message(
                                response,
                                "Không thể cập nhật giới thiệu"
                        )
                );
            }

            @Override
            public void onFailure(
                    Call<Profile> call,
                    Throwable error
            ) {

                if (call != updateBioCall
                        || call.isCanceled()
                        || !canHandleResponse()) {
                    return;
                }

                updateBioCall = null;

                setSubmitting(false);

                showToast(
                        "Không thể kết nối máy chủ. Vui lòng thử lại."
                );
            }
        });
    }

    // ==================================================
    // 8. TRẠNG THÁI CẬP NHẬT
    // ==================================================

    private void setSubmitting(boolean submitting) {

        isSubmitting = submitting;

        boolean canEdit = !submitting && profileLoaded;

        btnSubmit.setEnabled(canEdit);

        btnSubmit.setAlpha(
                canEdit ? 1f : 0.55f
        );

        edtBio.setEnabled(canEdit);

        tvSubmit.setText(
                submitting ? "Đang cập nhật..." : "Cập nhật"
        );
    }

    // ==================================================
    // 9. HIỂN THỊ THÔNG BÁO
    // ==================================================

    private void showToast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ==================================================
    // 10. GIẢI PHÓNG REQUEST
    // ==================================================

    @Override
    protected void onDestroy() {

        if (updateBioCall != null) {

            updateBioCall.cancel();

            updateBioCall = null;
        }

        super.onDestroy();
    }
}
