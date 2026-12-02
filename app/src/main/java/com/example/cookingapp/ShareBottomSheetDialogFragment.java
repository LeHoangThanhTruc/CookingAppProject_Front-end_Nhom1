package com.example.cookingapp;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.imageview.ShapeableImageView;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ShareBottomSheetDialogFragment extends BottomSheetDialogFragment {

    private int postId;
    // Quyền xem mặc định
    private String selectedPrivacy = Frame32PrivacyActivity.ONLY_ME;

    // Các View hiển thị quyền xem
    private ImageView imgPrivacyIcon;
    private TextView tvPrivacyText;
    private LinearLayout btnSelectPrivacy;
    private Button btnShareNow;

    // Launcher nhận kết quả từ Frame32
    private ActivityResultLauncher<Intent> privacyLauncher;

    // Lưu trạng thái quyền xem
    private static final String STATE_PRIVACY = "STATE_PRIVACY";

    // Ngăn người dùng chia sẻ nhiều lần liên tiếp
    private boolean isSharing = false;
    public ShareBottomSheetDialogFragment(int postId) {
        this.postId = postId;
    }
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Khôi phục quyền xem nếu Fragment được tái tạo
        if (savedInstanceState != null) {
            selectedPrivacy = Frame32PrivacyActivity.normalizePrivacy(
                    savedInstanceState.getString(STATE_PRIVACY)
            );
        }

        // Đăng ký nhận kết quả từ màn hình chọn quyền xem
        privacyLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {

                    if (result.getResultCode() != Activity.RESULT_OK
                            || result.getData() == null) {
                        return;
                    }

                    String privacy = result.getData().getStringExtra(
                            Frame32PrivacyActivity.EXTRA_PRIVACY
                    );

                    if (privacy == null) {
                        return;
                    }

                    selectedPrivacy =
                            Frame32PrivacyActivity.normalizePrivacy(privacy);

                    updatePrivacyUI();
                }
        );
    }
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.layout_bottom_sheet_share, container, false);

        // Views thông tin chủ tài khoản
        ShapeableImageView imgMyAvatar =
                view.findViewById(R.id.imgMyAvatar);

        TextView tvMyName =
                view.findViewById(R.id.tvMyName);

        EditText etShareCaption =
                view.findViewById(R.id.etShareCaption);

        // Views quản lý Privacy
        btnSelectPrivacy = view.findViewById(R.id.btnSelectPrivacy);
        imgPrivacyIcon = view.findViewById(R.id.imgPrivacyIcon);
        tvPrivacyText = view.findViewById(R.id.tvPrivacyText);

        // Nút chia sẻ
        btnShareNow = view.findViewById(R.id.btnShareNow);

        // Hiển thị quyền xem hiện tại
        updatePrivacyUI();

        // 1. Load Thông tin cá nhân của Chủ tài khoản (Avatar & Tên)
        loadUserProfile(imgMyAvatar, tvMyName);

        // 2. Mở màn hình chọn quyền xem và nhận kết quả
        btnSelectPrivacy.setOnClickListener(v -> {

            if (isSharing) {
                return;
            }

            Intent intent = Frame32PrivacyActivity.createIntent(
                    requireContext(),
                    selectedPrivacy
            );

            privacyLauncher.launch(intent);
        });

        // 3. Bấm "Chia sẻ ngay" lên Feed cá nhân
        btnShareNow.setOnClickListener(v -> {
            String caption = etShareCaption.getText().toString().trim();
            shareToFeed(caption);
        });

        return view;
    }
    // Cập nhật biểu tượng và tên quyền xem
    private void updatePrivacyUI() {

        if (imgPrivacyIcon == null || tvPrivacyText == null) {
            return;
        }

        switch (selectedPrivacy) {

            case Frame32PrivacyActivity.PUBLIC:

                imgPrivacyIcon.setImageResource(
                        R.drawable.public_globe
                );

                tvPrivacyText.setText("Công khai");

                break;

            case Frame32PrivacyActivity.FRIENDS:

                imgPrivacyIcon.setImageResource(
                        R.drawable.friends
                );

                tvPrivacyText.setText("Bạn bè");

                break;

            case Frame32PrivacyActivity.ONLY_ME:
            default:

                imgPrivacyIcon.setImageResource(
                        R.drawable.ic_lock
                );

                tvPrivacyText.setText("Chỉ mình tôi");

                break;
        }
    }
    // --- Hàm Load Thông tin Chủ tài khoản từ Backend ---
    private void loadUserProfile(ShapeableImageView imgMyAvatar, TextView tvMyName) {

        ApiService apiService = ApiClient.getAuthenticatedClient(requireContext()).create(ApiService.class);
        apiService.getMyProfile().enqueue(new Callback<Profile>() {
            @Override
            public void onResponse(Call<Profile> call, Response<Profile> response) {
                if (response.isSuccessful() && response.body() != null && getContext() != null) {
                    Profile myProfile = response.body();
                    tvMyName.setText(myProfile.getFullName());

                    if (myProfile.getAvatarUrl() != null && !myProfile.getAvatarUrl().isEmpty()) {
                        Glide.with(getContext())
                                .load(ApiClient.resolveUrl(myProfile.getAvatarUrl()))
                                .placeholder(R.drawable.bxs_user)
                                .into(imgMyAvatar);
                    }
                }
            }

            @Override
            public void onFailure(Call<Profile> call, Throwable t) {
                // Giữ nguyên fallback nếu không lấy được dữ liệu
            }
        });
    }

    // --- Chia sẻ lên Feed cá nhân ---
    private void shareToFeed(String caption) {

        // Ngăn gửi nhiều request chia sẻ cùng lúc
        if (isSharing || !isAdded()) {
            return;
        }

        setSharingState(true);

        ApiService apiService = ApiClient
                .getAuthenticatedClient(requireContext())
                .create(ApiService.class);

        // Tạo request với quyền xem thực tế đã chọn
        ApiService.ShareToFeedRequest request =
                new ApiService.ShareToFeedRequest(
                        caption,
                        selectedPrivacy
                );

        apiService.sharePostToFeed(postId, request)
                .enqueue(new Callback<Void>() {

                    @Override
                    public void onResponse(
                            Call<Void> call,
                            Response<Void> response
                    ) {

                        setSharingState(false);

                        if (!isAdded() || getView() == null) {
                            return;
                        }

                        if (response.isSuccessful()) {

                            Toast.makeText(
                                    requireContext(),
                                    "Đã chia sẻ lên Trang cá nhân!",
                                    Toast.LENGTH_SHORT
                            ).show();

                            dismiss();

                        } else {

                            Toast.makeText(
                                    requireContext(),
                                    ApiErrorUtils.message(
                                            response,
                                            "Không chia sẻ được bài viết"
                                    ),
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<Void> call,
                            Throwable t
                    ) {

                        setSharingState(false);

                        if (!isAdded() || getView() == null) {
                            return;
                        }

                        Toast.makeText(
                                requireContext(),
                                "Không kết nối được máy chủ",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }
    // Quản lý trạng thái khi đang gửi request
    private void setSharingState(boolean sharing) {

        isSharing = sharing;

        if (btnShareNow != null) {

            btnShareNow.setEnabled(!sharing);

            if (sharing) {
                btnShareNow.setText("Đang chia sẻ...");
            } else {
                btnShareNow.setText(R.string.ui_chia_se_ngay);
            }
        }

        if (btnSelectPrivacy != null) {
            btnSelectPrivacy.setEnabled(!sharing);
        }
    }
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {

        outState.putString(
                STATE_PRIVACY,
                selectedPrivacy
        );

        super.onSaveInstanceState(outState);
    }

    @Override
    public void onDestroyView() {

        imgPrivacyIcon = null;
        tvPrivacyText = null;
        btnSelectPrivacy = null;
        btnShareNow = null;

        super.onDestroyView();
    }
}
