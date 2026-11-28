package com.example.cookingapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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

    public ShareBottomSheetDialogFragment(int postId) {
        this.postId = postId;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.layout_bottom_sheet_share, container, false);

        // Views thông tin chủ tài khoản
        ShapeableImageView imgMyAvatar = view.findViewById(R.id.imgMyAvatar);
        TextView tvMyName = view.findViewById(R.id.tvMyName);
        LinearLayout btnSelectPrivacy = view.findViewById(R.id.btnSelectPrivacy);
        EditText etShareCaption = view.findViewById(R.id.etShareCaption);
        Button btnShareNow = view.findViewById(R.id.btnShareNow);

        // 1. Load Thông tin cá nhân của Chủ tài khoản (Avatar & Tên)
        loadUserProfile(imgMyAvatar, tvMyName);

        // 2. Chuyển sang Frame32PrivacyActivity chọn quyền xem
        btnSelectPrivacy.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), Frame32PrivacyActivity.class);
            startActivity(intent);
        });

        // 3. Bấm "Chia sẻ ngay" lên Feed cá nhân
        btnShareNow.setOnClickListener(v -> {
            String caption = etShareCaption.getText().toString().trim();
            shareToFeed(caption);
        });

        return view;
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
        ApiService apiService = ApiClient.getAuthenticatedClient(requireContext()).create(ApiService.class);
        apiService.sharePostToFeed(postId, new ApiService.ShareToFeedRequest(caption, "PUBLIC"))
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful()) {
                            Toast.makeText(getContext(), "Đã chia sẻ lên Trang cá nhân!", Toast.LENGTH_SHORT).show();
                            dismiss();
                        } else {
                            Toast.makeText(getContext(), ApiErrorUtils.message(response, "Không chia sẻ được bài viết"), Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable t) {
                        if (isAdded()) Toast.makeText(getContext(), "Không kết nối được máy chủ", Toast.LENGTH_LONG).show();
                    }
                });
    }

}
