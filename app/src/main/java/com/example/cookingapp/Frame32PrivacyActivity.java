package com.example.cookingapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

public class Frame32PrivacyActivity extends Activity {

    // Các giá trị Privacy thống nhất với Backend
    public static final String PUBLIC = "PUBLIC";
    public static final String FRIENDS = "FRIENDS";
    public static final String ONLY_ME = "ONLY_ME";

    // Key truyền và nhận dữ liệu
    public static final String EXTRA_PRIVACY = "EXTRA_PRIVACY";

    private static final String STATE_PRIVACY = "STATE_PRIVACY";

    // Quyền riêng tư mặc định
    private String selectedPrivacy = ONLY_ME;

    // Ba lựa chọn
    private View optionOnlyMe;
    private View optionFriends;
    private View optionPublic;

    // Ba dấu tích
    private TextView checkOnlyMe;
    private TextView checkFriends;
    private TextView checkPublic;

    // Tạo Intent để các màn hình khác mở Privacy
    public static Intent createIntent(
            Context context,
            String currentPrivacy
    ) {
        Intent intent = new Intent(
                context,
                Frame32PrivacyActivity.class
        );

        intent.putExtra(
                EXTRA_PRIVACY,
                normalizePrivacy(currentPrivacy)
        );

        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_frame_32_privacy);

        // Mặc định chưa xác nhận lựa chọn
        setResult(RESULT_CANCELED);

        initViews();

        // Khôi phục lựa chọn khi Activity được tái tạo
        if (savedInstanceState != null) {

            selectedPrivacy = normalizePrivacy(
                    savedInstanceState.getString(STATE_PRIVACY)
            );

        } else {

            // Nhận quyền xem hiện tại từ màn hình gọi
            selectedPrivacy = normalizePrivacy(
                    getIntent().getStringExtra(EXTRA_PRIVACY)
            );
        }

        setupEvents();

        updatePrivacyUI();
    }

    private void initViews() {

        optionOnlyMe = findViewById(R.id.privacy_only_me);
        optionFriends = findViewById(R.id.privacy_friends);
        optionPublic = findViewById(R.id.privacy_public);

        checkOnlyMe = findViewById(R.id.check_privacy_only_me);
        checkFriends = findViewById(R.id.check_privacy_friends);
        checkPublic = findViewById(R.id.check_privacy_public);
    }

    private void setupEvents() {

        // Quay lại mà không thay đổi quyền xem
        findViewById(R.id.button_back_privacy)
                .setOnClickListener(v -> finish());

        // Chọn Chỉ mình tôi
        optionOnlyMe.setOnClickListener(v ->
                selectPrivacy(ONLY_ME)
        );

        // Chọn Bạn bè
        optionFriends.setOnClickListener(v ->
                selectPrivacy(FRIENDS)
        );

        // Chọn Công khai
        optionPublic.setOnClickListener(v ->
                selectPrivacy(PUBLIC)
        );

        // Xác nhận lựa chọn
        findViewById(R.id.button_publish_recipe)
                .setOnClickListener(v -> confirmPrivacy());
    }

    private void selectPrivacy(String privacy) {

        selectedPrivacy = normalizePrivacy(privacy);

        updatePrivacyUI();
    }

    private void updatePrivacyUI() {

        updateOption(
                optionOnlyMe,
                checkOnlyMe,
                ONLY_ME.equals(selectedPrivacy)
        );

        updateOption(
                optionFriends,
                checkFriends,
                FRIENDS.equals(selectedPrivacy)
        );

        updateOption(
                optionPublic,
                checkPublic,
                PUBLIC.equals(selectedPrivacy)
        );
    }

    private void updateOption(
            View option,
            TextView check,
            boolean selected
    ) {

        // Cập nhật màu nền của lựa chọn
        option.setBackgroundResource(
                selected
                        ? R.drawable.bg_privacy_option_selected
                        : R.drawable.bg_privacy_option_outline
        );

        // Cập nhật nền của dấu tích
        check.setBackgroundResource(
                selected
                        ? R.drawable.bg_privacy_check_selected
                        : R.drawable.bg_privacy_check_empty
        );

        // Hiển thị hoặc ẩn dấu tích
        if (selected) {
            check.setText(R.string.ui_label_18);
        } else {
            check.setText("");
        }

        option.setSelected(selected);
    }

    private void confirmPrivacy() {

        Intent result = new Intent();

        result.putExtra(
                EXTRA_PRIVACY,
                selectedPrivacy
        );

        setResult(RESULT_OK, result);

        finish();
    }

    // Kiểm tra giá trị Privacy hợp lệ
    public static String normalizePrivacy(String privacy) {

        if (PUBLIC.equals(privacy)) {
            return PUBLIC;
        }

        if (FRIENDS.equals(privacy)) {
            return FRIENDS;
        }

        return ONLY_ME;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        outState.putString(
                STATE_PRIVACY,
                selectedPrivacy
        );

        super.onSaveInstanceState(outState);
    }
}