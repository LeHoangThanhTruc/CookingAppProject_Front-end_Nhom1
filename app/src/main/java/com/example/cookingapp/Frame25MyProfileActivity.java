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
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
public class Frame25MyProfileActivity extends AppCompatActivity implements OnCommentCountChangeListener {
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
    private Button secondaryFriend;
    private LinearLayout friendActions;

    private String friendStatus = "NONE";
    private Integer friendRequestId = null;
    private boolean isFriendActionPending = false;

    private RecyclerView posts;
    private PostAdapter postAdapter;
    private final ActivityResultLauncher<Intent> postDetailLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK
                                && result.getData() != null) {

                            int postId = result.getData()
                                    .getIntExtra("POST_ID", -1);

                            int newCommentCount = result.getData()
                                    .getIntExtra("NEW_COMMENT_COUNT", -1);

                            int newLikeCount = result.getData()
                                    .getIntExtra("NEW_LIKE_COUNT", -1);

                            boolean isLiked = result.getData()
                                    .getBooleanExtra("IS_LIKED", false);


                            if (postId != -1 && postAdapter != null) {

                                postAdapter.updatePostStats(
                                        postId,
                                        newCommentCount,
                                        newLikeCount,
                                        isLiked
                                );

                                // Đồng bộ trạng thái Save
                                if (result.getData().hasExtra("IS_SAVED")) {

                                    boolean isSaved = result.getData()
                                            .getBooleanExtra("IS_SAVED", false);

                                    postAdapter.updatePostSavedState(
                                            postId,
                                            isSaved
                                    );
                                }
                            }

                        }
                    }
            );
    private final List<Post> postList = new ArrayList<>();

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
        secondaryFriend = findViewById(R.id.button_secondary_friend);
        friendActions = findViewById(R.id.layout_friend_actions);
        posts = findViewById(R.id.profile_posts);
        posts.setLayoutManager(new LinearLayoutManager(this));
        posts.setNestedScrollingEnabled(false);

        postAdapter = new PostAdapter(
                this,
                postList,
                postDetailLauncher
        );

        posts.setAdapter(postAdapter);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        FrameNavigation.bindBack(this, R.id.button_back_profile);
        FrameNavigation.bindBack(this, R.id.btnBack);
        FrameNavigation.bind(this, R.id.menu_bio, v -> {
            if (ownProfile) startActivity(new Intent(this, Frame26BioActivity.class));
        });
        // Mở danh sách bạn bè của chủ trang cá nhân
        FrameNavigation.bind(this, R.id.menu_friends, v -> {

            if (displayedUserId <= 0) {
                return;
            }

            if (ownProfile) {

                // Danh sách bạn bè của mình
                startActivity(
                        new Intent(
                                this,
                                Frame27FriendsActivity.class
                        )
                );

            } else {

                // Danh sách bạn bè của người khác
                Intent intent =
                        Frame27FriendsActivity.createIntent(
                                this,
                                displayedUserId,
                                name.getText().toString()
                        );

                startActivity(intent);
            }
        });
        // Mở danh sách lời mời kết bạn
        FrameNavigation.bind(
                this,
                R.id.menu_friend_requests,
                v -> {

                    if (ownProfile) {

                        startActivity(
                                new Intent(
                                        this,
                                        FriendRequestsActivity.class
                                )
                        );
                    }
                }
        );
        // Mở màn hình tạo bài viết thường
        FrameNavigation.bind(
                this,
                R.id.menu_create_regular,
                v -> {

                    if (!ownProfile || displayedUserId <= 0) {
                        return;
                    }

                    if (!SessionManager.requireAuthenticated(this)) {
                        return;
                    }

                    startActivity(
                            new Intent(
                                    this,
                                    CreateRegularPostActivity.class
                            )
                    );
                }
        );
        // Mở màn hình tạo bài viết công thức
        FrameNavigation.bind(this, R.id.menu_create_recipe, v -> {
            if (ownProfile) startActivity(new Intent(this, Frame31CreateRecipeActivity.class));
        });
        // Mở danh sách bài viết đã lưu
        FrameNavigation.bind(this, R.id.menu_saved_posts, v -> {
            if (ownProfile) {
                startActivity(new Intent(this, SavedPostsActivity.class));
            }
        });
        addFriend.setOnClickListener(v -> handlePrimaryFriendAction());

        secondaryFriend.setOnClickListener(
                v -> handleSecondaryFriendAction()
        );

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
        displayedUserId = 0;

        friendStatus = "NONE";
        friendRequestId = null;
        isFriendActionPending = false;

        setOwnerActions(false);

        friendActions.setVisibility(View.GONE);
        addFriend.setVisibility(View.GONE);
        secondaryFriend.setVisibility(View.GONE);

        name.setText(R.string.ui_dang_tai_ho_so);
        username.setText("");
        bio.setText("");
        avatar.setImageResource(R.drawable.ic_person);
        postList.clear();

        if (postAdapter != null) {
            postAdapter.notifyDataSetChanged();
        }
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

        // Các chức năng chỉ dành cho chủ trang cá nhân
        for (int id : new int[]{
                R.id.menu_bio,
                R.id.menu_friend_requests,
                R.id.menu_create_regular,
                R.id.menu_create_recipe,
                R.id.menu_saved_posts
        }) {

            findViewById(id).setVisibility(
                    owner ? View.VISIBLE : View.GONE
            );
        }

        // Danh sách bạn bè được xem bởi tất cả người dùng
        findViewById(R.id.menu_friends)
                .setVisibility(View.VISIBLE);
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

                render(
                        profile.full_name,
                        profile.username,
                        profile.bio,
                        profile.avatar_url
                );

                // Tải trạng thái quan hệ bạn bè từ API mới
                loadFriendStatus(displayedUserId, request);

                // Tải danh sách bài viết của chủ trang cá nhân
                loadPosts(displayedUserId, request);
            }
            @Override public void onFailure(Call<ApiService.OtherProfile> call, Throwable error) {
                if (current(request)) message("Không tải được hồ sơ người dùng");
            }
        });
    }

    // =====================================================
// QUẢN LÝ TRẠNG THÁI QUAN HỆ BẠN BÈ
// =====================================================

    // 1. Tải trạng thái quan hệ từ Backend
    private void loadFriendStatus(int userId, int request) {

        if (!current(request) || ownProfile || userId <= 0) {
            return;
        }

        friendActions.setVisibility(View.VISIBLE);

        addFriend.setVisibility(View.VISIBLE);
        addFriend.setText("Đang tải...");
        addFriend.setEnabled(false);

        secondaryFriend.setVisibility(View.GONE);

        api.getProfileFriendStatus(userId)
                .enqueue(new Callback<ApiService.FriendStatusResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.FriendStatusResponse> call,
                            Response<ApiService.FriendStatusResponse> response) {

                        if (!current(request)
                                || displayedUserId != userId) {
                            return;
                        }

                        if (!check(response)) {
                            friendActions.setVisibility(View.GONE);
                            return;
                        }

                        ApiService.FriendStatusResponse result =
                                response.body();

                        if (result.data == null
                                || result.data.friend_status == null
                                || result.data.profile_user_id != userId) {

                            friendActions.setVisibility(View.GONE);
                            message("Dữ liệu quan hệ bạn bè không hợp lệ");
                            return;
                        }

                        friendStatus = result.data.friend_status;
                        friendRequestId = result.data.request_id;

                        renderFriendActions();
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.FriendStatusResponse> call,
                            Throwable error) {

                        if (!current(request)
                                || displayedUserId != userId) {
                            return;
                        }

                        friendActions.setVisibility(View.GONE);
                        message("Không tải được trạng thái bạn bè");
                    }
                });
    }


    // 2. Hiển thị các nút theo trạng thái
    private void renderFriendActions() {

        if (ownProfile || "SELF".equals(friendStatus)) {
            friendActions.setVisibility(View.GONE);
            return;
        }

        friendActions.setVisibility(View.VISIBLE);

        // Đặt lại giao diện mặc định
        addFriend.setVisibility(View.VISIBLE);
        addFriend.setEnabled(!isFriendActionPending);

        addFriend.setBackgroundTintList(null);
        addFriend.setTextColor(Color.WHITE);

        secondaryFriend.setVisibility(View.GONE);
        secondaryFriend.setEnabled(!isFriendActionPending);

        switch (friendStatus) {

            case "NONE":

                addFriend.setText("Kết bạn");
                break;

            case "PENDING_OUTGOING":

                addFriend.setText("Thu hồi lời mời");

                addFriend.setBackgroundTintList(
                        ColorStateList.valueOf(
                                Color.parseColor("#DFE8D9")
                        )
                );

                addFriend.setTextColor(
                        Color.parseColor("#315638")
                );

                addFriend.setEnabled(
                        !isFriendActionPending
                                && friendRequestId != null
                );

                break;

            case "PENDING_INCOMING":

                addFriend.setText("Chấp nhận");

                secondaryFriend.setVisibility(View.VISIBLE);
                secondaryFriend.setText("Từ chối");

                addFriend.setEnabled(
                        !isFriendActionPending
                                && friendRequestId != null
                );

                secondaryFriend.setEnabled(
                        !isFriendActionPending
                                && friendRequestId != null
                );

                break;

            case "ACCEPTED":

                addFriend.setText("Bạn bè");
                addFriend.setEnabled(false);

                secondaryFriend.setVisibility(View.VISIBLE);
                secondaryFriend.setText("Hủy kết bạn");

                break;

            default:

                friendActions.setVisibility(View.GONE);
                break;
        }
    }


    // 3. Xử lý khi nhấn nút chính
    private void handlePrimaryFriendAction() {

        if (ownProfile
                || displayedUserId <= 0
                || isFriendActionPending) {
            return;
        }

        switch (friendStatus) {

            case "NONE":
                sendFriendRequest();
                break;

            case "PENDING_OUTGOING":
                cancelFriendRequest();
                break;

            case "PENDING_INCOMING":
                acceptFriendRequest();
                break;

            case "ACCEPTED":
                // Chỉ hiển thị trạng thái Bạn bè
                break;
        }
    }


    // 4. Xử lý khi nhấn nút phụ
    private void handleSecondaryFriendAction() {

        if (ownProfile
                || displayedUserId <= 0
                || isFriendActionPending) {
            return;
        }

        switch (friendStatus) {

            case "PENDING_INCOMING":
                rejectFriendRequest();
                break;

            case "ACCEPTED":
                confirmRemoveFriend();
                break;
        }
    }


    // 5. Gửi lời mời kết bạn
    private void sendFriendRequest() {

        if (!"NONE".equals(friendStatus)) {
            return;
        }

        executeFriendAction(
                api.sendFriendRequest(
                        new ApiService.FriendRequestBody(
                                displayedUserId
                        )
                ),
                "Đã gửi lời mời kết bạn"
        );
    }


    // 6. Thu hồi lời mời đã gửi
    private void cancelFriendRequest() {

        if (!"PENDING_OUTGOING".equals(friendStatus)
                || friendRequestId == null) {
            return;
        }

        executeFriendAction(
                api.cancelFriendRequest(friendRequestId),
                "Đã thu hồi lời mời kết bạn"
        );
    }


    // 7. Chấp nhận lời mời
    private void acceptFriendRequest() {

        if (!"PENDING_INCOMING".equals(friendStatus)
                || friendRequestId == null) {
            return;
        }

        executeFriendAction(
                api.acceptFriendRequest(friendRequestId),
                "Đã chấp nhận lời mời kết bạn"
        );
    }


    // 8. Từ chối lời mời
    private void rejectFriendRequest() {

        if (!"PENDING_INCOMING".equals(friendStatus)
                || friendRequestId == null) {
            return;
        }

        executeFriendAction(
                api.rejectFriendRequest(friendRequestId),
                "Đã từ chối lời mời kết bạn"
        );
    }


    // 9. Xác nhận trước khi hủy kết bạn
    private void confirmRemoveFriend() {

        if (!"ACCEPTED".equals(friendStatus)) {
            return;
        }

        final int targetUserId = displayedUserId;
        final int request = generation;

        new AlertDialog.Builder(this)
                .setTitle("Hủy kết bạn")
                .setMessage(
                        "Bạn có chắc chắn muốn hủy kết bạn với "
                                + name.getText() + " không?"
                )
                .setNegativeButton("Không", null)
                .setPositiveButton("Hủy kết bạn", (dialog, which) -> {

                    if (!current(request)
                            || displayedUserId != targetUserId
                            || !"ACCEPTED".equals(friendStatus)
                            || isFriendActionPending) {
                        return;
                    }

                    removeFriend();
                })
                .show();
    }


    // 10. Hủy kết bạn
    private void removeFriend() {

        if (!"ACCEPTED".equals(friendStatus)) {
            return;
        }

        executeFriendAction(
                api.removeFriend(displayedUserId),
                "Đã hủy kết bạn"
        );
    }


    // 11. Hàm xử lý chung cho các API Friend
    private <T> void executeFriendAction(
            Call<T> action,
            String successMessage) {

        if (ownProfile
                || displayedUserId <= 0
                || isFriendActionPending) {
            return;
        }

        final int request = generation;
        final int targetUserId = displayedUserId;

        isFriendActionPending = true;

        addFriend.setEnabled(false);
        secondaryFriend.setEnabled(false);

        action.enqueue(new Callback<T>() {

            @Override
            public void onResponse(
                    Call<T> call,
                    Response<T> response) {

                if (!current(request)
                        || displayedUserId != targetUserId) {
                    return;
                }

                isFriendActionPending = false;

                // Phiên đăng nhập không hợp lệ
                if (response.code() == 401) {

                    SessionManager.redirectToLogin(
                            Frame25MyProfileActivity.this
                    );

                    return;
                }

                if (response.isSuccessful()) {

                    message(successMessage);

                } else {

                    message(
                            ApiErrorUtils.message(
                                    response,
                                    "Không thực hiện được thao tác kết bạn"
                            )
                    );
                }

                // Vô hiệu hóa các callback tải dữ liệu cũ
                final int refreshRequest = ++generation;

                // Lấy lại trạng thái chính xác từ Backend
                loadFriendStatus(
                        targetUserId,
                        refreshRequest
                );

                // Xóa dữ liệu bài viết cũ
                postList.clear();
                postAdapter.notifyDataSetChanged();

                // Tải lại bài viết theo quyền xem hiện tại
                loadPosts(
                        targetUserId,
                        refreshRequest
                );
            }

            @Override
            public void onFailure(
                    Call<T> call,
                    Throwable error) {

                if (!current(request)
                        || displayedUserId != targetUserId) {
                    return;
                }

                isFriendActionPending = false;

                message("Không xác nhận được kết quả thao tác");

                // Kiểm tra lại vì Backend có thể đã xử lý
                // thành công trước khi mất kết nối
                final int refreshRequest = ++generation;

                loadFriendStatus(
                        targetUserId,
                        refreshRequest
                );

                postList.clear();
                postAdapter.notifyDataSetChanged();

                loadPosts(
                        targetUserId,
                        refreshRequest
                );
            }
        });
    }

    private void loadPosts(int userId, int request) {

        api.getPersonalProfilePosts(userId)
                .enqueue(new Callback<FeedResponse>() {

                    @Override
                    public void onResponse(
                            Call<FeedResponse> call,
                            Response<FeedResponse> response) {

                        if (!current(request) || !check(response)) {
                            return;
                        }

                        postList.clear();

                        List<Post> data = response.body().getData();

                        if (data != null) {
                            postList.addAll(data);
                        }

                        postAdapter.notifyDataSetChanged();

                        if (postList.isEmpty()) {
                            message("Chưa có bài viết");
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<FeedResponse> call,
                            Throwable error) {

                        if (current(request)) {
                            message("Không tải được bài viết: "
                                    + error.getMessage());
                        }
                    }
                });
    }

    private void message(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
    @Override
    public void onCommentCountChanged(int postId, int newCount) {
        if (postAdapter != null) {
            postAdapter.updateCommentCount(postId, newCount);
        }
    }

    public ActivityResultLauncher<Intent> getPostDetailLauncher() {
        return postDetailLauncher;
    }
}
