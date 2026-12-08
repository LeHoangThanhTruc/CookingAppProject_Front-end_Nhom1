package com.example.cookingapp;

import android.widget.ImageView;

import com.bumptech.glide.Glide;

public final class ProfileImageLoader {

    private ProfileImageLoader() {
    }

    public static void load(
            ImageView imageView,
            String avatarUrl
    ) {

        if (imageView == null) {
            return;
        }

        // Hủy yêu cầu tải ảnh cũ
        Glide.with(imageView).clear(imageView);

        // Không để màu tint ảnh hưởng avatar thật
        imageView.clearColorFilter();
        imageView.setImageTintList(null);

        // Hiển thị avatar mặc định trước
        imageView.setImageResource(R.drawable.bxs_user);

        // Người dùng chưa có avatar
        if (avatarUrl == null
                || avatarUrl.trim().isEmpty()
                || "null".equalsIgnoreCase(avatarUrl.trim())) {
            return;
        }

        String resolvedUrl;

        try {
            resolvedUrl = ApiClient.resolveUrl(avatarUrl);
        } catch (IllegalArgumentException e) {
            return;
        }

        if (resolvedUrl == null
                || resolvedUrl.trim().isEmpty()) {
            return;
        }

        // Tải avatar thật
        Glide.with(imageView)
                .load(resolvedUrl)
                .placeholder(R.drawable.bxs_user)
                .error(R.drawable.bxs_user)
                .fallback(R.drawable.bxs_user)
                .circleCrop()
                .into(imageView);
    }
}