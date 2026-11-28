package com.example.cookingapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class Frame25MyProfileActivity extends Activity {
    public static final String EXTRA_USER_ID = "USER_ID";
    private int requestedUserId;
    private int displayedUserId;
    private int generation;
    private String accountToken;
    private boolean ownProfile;
    private ApiService api;
    private TextView name, username, bio;
    private ImageView avatar;
    private Button addFriend;
    private LinearLayout posts;

    public static Intent createIntent(Context context) {
        return new Intent(context, Frame25MyProfileActivity.class);
    }

    public static Intent createIntent(Context context, int userId) {
        if (userId <= 0) throw new IllegalArgumentException("userId must be positive");
        return createIntent(context).putExtra(EXTRA_USER_ID, userId);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_frame_25_my_profile);
        if (!SessionManager.requireAuthenticated(this)) return;
        avatar = findViewById(R.id.ivProfileAvatar);
        name = findViewById(R.id.tvProfileFullName);
        username = findViewById(R.id.tvProfileUsername);
        bio = findViewById(R.id.tvProfileBio);
        addFriend = findViewById(R.id.button_add_friend);
        posts = findViewById(R.id.profile_posts);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        FrameNavigation.bindBack(this, R.id.button_back_profile);
        FrameNavigation.bindBack(this, R.id.btnBack);
        FrameNavigation.bind(this, R.id.menu_bio, v -> {
            if (ownProfile) startActivity(new Intent(this, Frame26BioActivity.class));
        });
        FrameNavigation.bind(this, R.id.menu_friends, v -> {
            if (ownProfile) startActivity(new Intent(this, Frame27FriendsActivity.class));
        });
        FrameNavigation.bind(this, R.id.menu_create_recipe, v -> {
            if (ownProfile) startActivity(new Intent(this, Frame31CreateRecipeActivity.class));
        });
        addFriend.setOnClickListener(v -> sendFriendRequest());
        readTarget();
    }

    private void readTarget() {
        requestedUserId = getIntent().getIntExtra(EXTRA_USER_ID, 0);
        if (getIntent().hasExtra(EXTRA_USER_ID) && requestedUserId <= 0) {
            message("Người dùng không hợp lệ");
            finish();
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readTarget();
        // onResume reloads the target after CLEAR_TOP | SINGLE_TOP navigation.
    }

    @Override protected void onResume() {
        super.onResume();
        if (api == null || isFinishing()) return;
        if (!SessionManager.requireAuthenticated(this)) return;
        accountToken = SessionManager.getAccessToken(this);
        final int request = ++generation;
        ownProfile = false;
        setOwnerActions(false);
        addFriend.setVisibility(View.GONE);
        name.setText(R.string.ui_dang_tai_ho_so);
        username.setText("");
        bio.setText("");
        avatar.setImageResource(R.drawable.ic_person);
        posts.removeAllViews();
        api.getMyProfile().enqueue(new Callback<Profile>() {
            @Override public void onResponse(Call<Profile> call, Response<Profile> response) {
                if (!current(request) || !check(response)) return;
                Profile me = response.body();
                ownProfile = requestedUserId == 0 || requestedUserId == me.getId();
                setOwnerActions(ownProfile);
                if (ownProfile) {
                    displayedUserId = me.getId();
                    render(me.getFullName(), me.getUsername(), me.getBio(), me.getAvatarUrl());
                    loadPosts(displayedUserId, request);
                } else loadOtherProfile(requestedUserId, request);
            }
            @Override public void onFailure(Call<Profile> call, Throwable error) {
                if (current(request)) message("Không tải được hồ sơ");
            }
        });
    }

    private boolean current(int request) {
        return request == generation && !isFinishing() && !isDestroyed()
                && java.util.Objects.equals(accountToken, SessionManager.getAccessToken(this));
    }

    private boolean check(Response<?> response) {
        if (response.code() == 401) {
            SessionManager.redirectToLogin(this);
            return false;
        }
        if (!response.isSuccessful() || response.body() == null) {
            message(ApiErrorUtils.message(response, "Không tải được dữ liệu"));
            return false;
        }
        return true;
    }

    private void setOwnerActions(boolean owner) {
        for (int id : new int[]{R.id.menu_bio, R.id.menu_friends, R.id.menu_create_recipe})
            findViewById(id).setVisibility(owner ? View.VISIBLE : View.GONE);
    }

    private void render(String fullName, String account, String introduction, String image) {
        name.setText(ProfileActivitySupport.valueOrFallback(fullName, account));
        UiText.set(username, R.string.ui_1_s, account);
        bio.setText(ProfileActivitySupport.valueOrFallback(introduction, "Chưa có giới thiệu"));
        ProfileImageLoader.load(avatar, image);
    }

    private void loadOtherProfile(int userId, int request) {
        api.getUserProfile(userId).enqueue(new Callback<ApiService.OtherProfile>() {
            @Override public void onResponse(Call<ApiService.OtherProfile> call, Response<ApiService.OtherProfile> response) {
                if (!current(request) || !check(response)) return;
                ApiService.OtherProfile profile = response.body();
                displayedUserId = profile.id;
                render(profile.full_name, profile.username, profile.bio, profile.avatar_url);
                addFriend.setVisibility(View.VISIBLE);
                addFriend.setEnabled(profile.friend_status == null);
                addFriend.setText(profile.friend_status == null ? "Kết bạn" :
                        ("ACCEPTED".equals(profile.friend_status) ? "Bạn bè" : "Đã có lời mời kết bạn"));
                loadPosts(userId, request);
            }
            @Override public void onFailure(Call<ApiService.OtherProfile> call, Throwable error) {
                if (current(request)) message("Không tải được hồ sơ người dùng");
            }
        });
    }

    private void sendFriendRequest() {
        if (ownProfile || displayedUserId <= 0) return;
        final int request = generation;
        addFriend.setEnabled(false);
        api.sendFriendRequest(new ApiService.FriendRequestBody(displayedUserId))
                .enqueue(new Callback<ApiService.FriendRequestItem>() {
                    @Override public void onResponse(Call<ApiService.FriendRequestItem> call, Response<ApiService.FriendRequestItem> response) {
                        if (!current(request)) return;
                        if (check(response)) addFriend.setText(R.string.ui_da_gui_loi_moi);
                        else addFriend.setEnabled(true);
                    }
                    @Override public void onFailure(Call<ApiService.FriendRequestItem> call, Throwable error) {
                        if (!current(request)) return;
                        addFriend.setEnabled(true);
                        message("Không gửi được lời mời");
                    }
                });
    }

    private void loadPosts(int userId, int request) {
        api.getUserPosts(userId).enqueue(new Callback<List<ApiService.UserPost>>() {
            @Override public void onResponse(Call<List<ApiService.UserPost>> call, Response<List<ApiService.UserPost>> response) {
                if (!current(request) || !check(response)) return;
                posts.removeAllViews();
                if (response.body().isEmpty()) addPostText("Chưa có bài viết");
                for (ApiService.UserPost post : response.body()) {
                    String title = post.recipe_title == null ? "" : post.recipe_title + "\n";
                    TextView row = addPostText(title + (post.caption == null ? "" : post.caption));
                    if ("RECIPE".equals(post.post_type)) row.setOnClickListener(v -> {
                        Intent intent = new Intent(Frame25MyProfileActivity.this, RecipeDetailActivity.class);
                        intent.putExtra("POST_ID", post.id);
                        startActivity(intent);
                    });
                }
            }
            @Override public void onFailure(Call<List<ApiService.UserPost>> call, Throwable error) {
                if (current(request)) message("Không tải được bài viết");
            }
        });
    }

    private TextView addPostText(String text) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextSize(16);
        row.setPadding(0, 16, 0, 16);
        posts.addView(row);
        return row;
    }

    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
}
