package com.example.cookingapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

//Sau khi bấm +4
public class PostDetailActivity extends AppCompatActivity implements OnCommentCountChangeListener {
    private Post post;
    private ImageView imgHeaderLike;
    private TextView tvHeaderLikeCount, tvHeaderCommentCount;
    private FullMediaAdapter fullMediaAdapter;
    private RecyclerView rvFullMediaList;
    // Các View hiển thị nội dung Recipe
    private LinearLayout layoutDetailRecipe;
    private LinearLayout layoutDetailIngredientMedia;
    private LinearLayout layoutDetailStepsContainer;

    private TextView tvDetailRecipeTitle;
    private TextView tvDetailCookingTime;
    private TextView tvDetailServings;
    private TextView tvDetailDifficulty;
    private TextView tvDetailIngredientsList;

    private ImageView imgDetailRecipeCover;

    // Nút lưu bài viết
    private LinearLayout btnHeaderSave;
    private ImageView imgHeaderSave;
    private boolean isSaveRequestPending = false;
    private boolean isDetailLoading = false;

    // Quản lý request tải chi tiết bài viết
    private Call<PostDetailResponse> detailCall;

    // Quản lý thao tác Like
    private boolean isLikeRequestPending = false;

    // Đánh dấu cần tải lại khi quay về Activity
    private boolean needsDetailRefresh = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_post_detail);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { handleBack(); }
        });

        ImageView btnBack = findViewById(R.id.btnBack);
        TextView tvTitle = findViewById(R.id.tvTitle);
        rvFullMediaList = findViewById(R.id.rvFullMediaList);

        // Ánh xạ các View của Recipe
        layoutDetailRecipe = findViewById(R.id.layoutDetailRecipe);

        layoutDetailIngredientMedia =
                findViewById(R.id.layoutDetailIngredientMedia);

        layoutDetailStepsContainer =
                findViewById(R.id.layoutDetailStepsContainer);

        tvDetailRecipeTitle =
                findViewById(R.id.tvDetailRecipeTitle);

        tvDetailCookingTime =
                findViewById(R.id.tvDetailCookingTime);

        tvDetailServings =
                findViewById(R.id.tvDetailServings);

        tvDetailDifficulty =
                findViewById(R.id.tvDetailDifficulty);

        tvDetailIngredientsList =
                findViewById(R.id.tvDetailIngredientsList);

        imgDetailRecipeCover =
                findViewById(R.id.imgDetailRecipeCover);

        // Ánh xạ nút Save
        btnHeaderSave = findViewById(R.id.btnHeaderSave);
        imgHeaderSave = findViewById(R.id.imgHeaderSave);

        // Header Views
        ImageView imgHeaderAvatar = findViewById(R.id.imgHeaderAvatar);
        TextView tvHeaderAuthor = findViewById(R.id.tvHeaderAuthor);
        TextView tvHeaderTimeAgo = findViewById(R.id.tvHeaderTimeAgo);
        ImageView imgHeaderPrivacy = findViewById(R.id.imgHeaderPrivacy);
        TextView tvHeaderCaption = findViewById(R.id.tvHeaderCaption);

        LinearLayout btnHeaderLike = findViewById(R.id.btnHeaderLike);
        imgHeaderLike = findViewById(R.id.imgHeaderLike);
        tvHeaderLikeCount = findViewById(R.id.tvHeaderLikeCount);

        LinearLayout btnHeaderComment = findViewById(R.id.btnHeaderComment);
        tvHeaderCommentCount = findViewById(R.id.tvHeaderCommentCount);

        LinearLayout btnHeaderShare = findViewById(R.id.btnHeaderShare);
        TextView tvHeaderShareCount = findViewById(R.id.tvHeaderShareCount);

        btnBack.setOnClickListener(v -> finishWithResult());
        // Mở Trang cá nhân khi nhấn avatar
        imgHeaderAvatar.setOnClickListener(
                v -> openAuthorProfile()
        );

        // Mở Trang cá nhân khi nhấn tên tác giả
        tvHeaderAuthor.setOnClickListener(
                v -> openAuthorProfile()
        );

        post = (Post) getIntent().getSerializableExtra("POST_DATA");
        if (post != null) {
            // 1. Đổ dữ liệu tạm thời từ Intent lên UI cho mượt
            bindPostDataToUI(tvTitle, tvHeaderAuthor, imgHeaderAvatar, tvHeaderTimeAgo,
                    imgHeaderPrivacy, tvHeaderCaption, tvHeaderShareCount);


            // Sự kiện Bình luận Header
            btnHeaderComment.setOnClickListener(v -> {
                CommentBottomSheetDialogFragment cmtSheet = new CommentBottomSheetDialogFragment(post.getPostId());
                cmtSheet.show(getSupportFragmentManager(), "PostHeaderCommentSheet");
            });

            // Logic Thả tim Header
            View.OnClickListener likeClickListener = v -> {

                if (post == null
                        || isDetailLoading
                        || isLikeRequestPending
                        || needsDetailRefresh) {
                    return;
                }

                final int currentLikes = post.getLikeCount();
                final boolean previousLiked = post.isLiked();

                isLikeRequestPending = true;

                if (previousLiked) {

                    post.setLiked(false);

                    post.setLikeCount(
                            Math.max(0, currentLikes - 1)
                    );

                } else {

                    post.setLiked(true);
                    post.setLikeCount(currentLikes + 1);
                }

                updateHeaderLikeUI();

                ApiService apiService =
                        ApiClient.getAuthenticatedClient(this)
                                .create(ApiService.class);

                apiService.toggleLike(
                        post.getPostId(),
                        1
                ).enqueue(new Callback<Void>() {

                    @Override
                    public void onResponse(
                            Call<Void> call,
                            Response<Void> response
                    ) {

                        isLikeRequestPending = false;

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (response.code() == 401) {

                            SessionManager.redirectToLogin(
                                    PostDetailActivity.this
                            );

                            return;
                        }

                        if (response.code() == 403
                                || response.code() == 404) {

                            Toast.makeText(
                                    PostDetailActivity.this,
                                    "Bài viết không còn khả dụng",
                                    Toast.LENGTH_SHORT
                            ).show();

                            finish();
                            return;
                        }

                        if (!response.isSuccessful()) {

                            post.setLiked(previousLiked);
                            post.setLikeCount(currentLikes);

                            updateHeaderLikeUI();

                            Toast.makeText(
                                    PostDetailActivity.this,
                                    "Không thể thực hiện thao tác thích",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }

                        refreshDetailIfNeeded();
                    }

                    @Override
                    public void onFailure(
                            Call<Void> call,
                            Throwable t
                    ) {

                        isLikeRequestPending = false;

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        post.setLiked(previousLiked);
                        post.setLikeCount(currentLikes);

                        updateHeaderLikeUI();

                        refreshDetailIfNeeded();
                    }
                });
            };

            btnHeaderLike.setOnClickListener(likeClickListener);

            btnHeaderShare.setOnClickListener(v -> {
                ShareBottomSheetDialogFragment shareSheet = new ShareBottomSheetDialogFragment(post.getPostId());
                shareSheet.show(getSupportFragmentManager(), "ShareSheet");
            });
            btnHeaderSave.setOnClickListener(v -> togglePostSave());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (isFinishing() || isDestroyed()) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        if (post == null) {
            finish();
            return;
        }

        needsDetailRefresh = true;

        refreshDetailIfNeeded();
    }

    @Override
    protected void onPause() {
        super.onPause();

        // Hủy request GET cũ để tránh sử dụng
        // kết quả kiểm tra quyền xem đã lỗi thời
        if (detailCall != null) {
            detailCall.cancel();
            detailCall = null;
        }

        isDetailLoading = false;
        needsDetailRefresh = true;
    }

    private void refreshDetailIfNeeded() {

        if (!needsDetailRefresh
                || isFinishing()
                || isDestroyed()
                || isDetailLoading
                || isSaveRequestPending
                || isLikeRequestPending) {
            return;
        }

        needsDetailRefresh = false;

        fetchPostDetailFromDatabase();
    }
    // ==========================================
    // LẤY DỮ LIỆU CHI TIẾT MỚI NHẤT TỪ BACKEND
    // ==========================================


    public void fetchPostDetailFromDatabase() {

        if (post == null
                || isDetailLoading
                || isSaveRequestPending
                || isLikeRequestPending
                || isFinishing()
                || isDestroyed()) {
            return;
        }

        isDetailLoading = true;

        // Tạm ẩn nội dung trong lúc kiểm tra quyền xem
        findViewById(android.R.id.content)
                .setVisibility(View.INVISIBLE);

        updateHeaderSaveUI();

        ApiService apiService =
                ApiClient.getAuthenticatedClient(this)
                        .create(ApiService.class);

        detailCall = apiService.getPostDetail(
                post.getPostId(),
                1
        );

        detailCall.enqueue(new Callback<PostDetailResponse>() {

            @Override
            public void onResponse(
                    Call<PostDetailResponse> call,
                    Response<PostDetailResponse> response
            ) {

                // Bỏ qua callback của request cũ đã bị hủy
                if (call != detailCall || call.isCanceled()) {
                    return;
                }

                detailCall = null;
                isDetailLoading = false;

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                // Phiên đăng nhập không hợp lệ
                if (response.code() == 401) {

                    SessionManager.redirectToLogin(
                            PostDetailActivity.this
                    );

                    return;
                }

                if (response.code() == 403
                        || response.code() == 404) {

                    Toast.makeText(
                            PostDetailActivity.this,
                            "Bài viết không còn khả dụng",
                            Toast.LENGTH_SHORT
                    ).show();

                    finish();
                    return;
                }

                if (!response.isSuccessful()
                        || response.body() == null) {

                    Toast.makeText(
                            PostDetailActivity.this,
                            "Không thể xác minh quyền xem bài viết",
                            Toast.LENGTH_SHORT
                    ).show();

                    finish();
                    return;
                }

                Post updatedPost =
                        response.body().getPost();

                if (updatedPost == null) {

                    Toast.makeText(
                            PostDetailActivity.this,
                            "Không tải được nội dung bài viết",
                            Toast.LENGTH_SHORT
                    ).show();

                    finish();
                    return;
                }

                // Cập nhật dữ liệu bài viết
                post.setLikeCount(
                        updatedPost.getLikeCount()
                );

                post.setCommentCount(
                        updatedPost.getCommentCount()
                );

                post.setShareCount(
                        updatedPost.getShareCount()
                );

                post.setLiked(
                        updatedPost.isLiked()
                );

                post.setSaved(
                        updatedPost.isSaved()
                );

                post.setMediaList(
                        updatedPost.getMediaList()
                );

                post.setRecipeDetails(
                        updatedPost.getRecipeDetails()
                );

                // Cập nhật lại nội dung bài viết
                bindPostContent();

                // Cập nhật trạng thái Like và Save
                updateHeaderLikeUI();

                updateHeaderSaveUI();

                // Cập nhật số bình luận
                if (tvHeaderCommentCount != null) {

                    tvHeaderCommentCount.setText(
                            String.valueOf(
                                    post.getCommentCount()
                            )
                    );
                }

                // Cập nhật số lượt chia sẻ
                TextView tvHeaderShareCount =
                        findViewById(
                                R.id.tvHeaderShareCount
                        );

                tvHeaderShareCount.setText(
                        String.valueOf(
                                post.getShareCount()
                        )
                );

                // Chỉ hiển thị sau khi Backend xác nhận quyền xem
                findViewById(android.R.id.content)
                        .setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(
                    Call<PostDetailResponse> call,
                    Throwable t
            ) {

                if (call != detailCall || call.isCanceled()) {
                    return;
                }

                detailCall = null;
                isDetailLoading = false;

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                android.util.Log.e(
                        "PostDetailActivity",
                        "Không thể tải chi tiết bài viết",
                        t
                );

                Toast.makeText(
                        PostDetailActivity.this,
                        "Không thể kiểm tra quyền xem bài viết",
                        Toast.LENGTH_SHORT
                ).show();

                finish();
            }
        });
    }


    // ==========================================
    // MỞ TRANG CÁ NHÂN CỦA TÁC GIẢ
    // ==========================================

    private void openAuthorProfile() {

        if (post == null || post.getAuthor() == null) {
            return;
        }

        int userId = post.getAuthor().getUserId();

        if (userId <= 0) {
            return;
        }

        if (isSaveRequestPending || isLikeRequestPending) {
            Toast.makeText(
                    this,
                    "Đang xử lý thao tác bài viết, vui lòng chờ",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = Frame25MyProfileActivity.createIntent(
                this,
                userId
        );

        startActivity(intent);
    }

    private void bindPostDataToUI(TextView tvTitle, TextView tvHeaderAuthor, ImageView imgHeaderAvatar,
                                  TextView tvHeaderTimeAgo, ImageView imgHeaderPrivacy,
                                  TextView tvHeaderCaption, TextView tvHeaderShareCount) {
        if (post.getAuthor() != null) {
            UiText.set(tvTitle, R.string.ui_bai_viet_cua_1_s, post.getAuthor().getUsername());
            tvHeaderAuthor.setText(post.getAuthor().getUsername());
        }

        ProfileImageLoader.load(
                imgHeaderAvatar,
                post.getAuthor() != null
                        ? post.getAuthor().getAvatarUrl()
                        : null
        );

        if (post.getCreatedAt() != null) {
            tvHeaderTimeAgo.setText(PostAdapter.getTimeAgo(post.getCreatedAt()));
        }

        if (post.getPrivacy() != null) {
            switch (post.getPrivacy().toUpperCase(java.util.Locale.ROOT)) {
                case "PUBLIC":
                    imgHeaderPrivacy.setImageResource(R.drawable.public_globe);
                    break;
                case "FRIENDS":
                    imgHeaderPrivacy.setImageResource(R.drawable.friends);
                    break;
                case "ONLY_ME":
                    imgHeaderPrivacy.setImageResource(R.drawable.ic_lock);
                    break;
            }
        }

        if (post.getCaption() != null && !post.getCaption().trim().isEmpty()) {
            tvHeaderCaption.setVisibility(View.VISIBLE);
            tvHeaderCaption.setText(post.getCaption());
        }

        updateHeaderLikeUI();
        updateHeaderSaveUI();

        if (tvHeaderCommentCount != null) tvHeaderCommentCount.setText(String.valueOf(post.getCommentCount()));
        if (tvHeaderShareCount != null) tvHeaderShareCount.setText(String.valueOf(post.getShareCount()));

        // Hiển thị nội dung theo loại bài viết
        bindPostContent();
    }

    // ==========================================
    // HIỂN THỊ NỘI DUNG CHI TIẾT RECIPE
    // ==========================================

    private void bindRecipeContent(Post.RecipeDetails rec) {

        // Reset dữ liệu cũ
        tvDetailRecipeTitle.setText("");
        tvDetailCookingTime.setText("");
        tvDetailServings.setText("");
        tvDetailDifficulty.setText("");
        tvDetailIngredientsList.setText("");

        RecipeMediaRenderer.bindCover(
                imgDetailRecipeCover,
                null
        );

        RecipeMediaRenderer.clearContainer(
                layoutDetailIngredientMedia
        );

        RecipeMediaRenderer.clearContainer(
                layoutDetailStepsContainer
        );

        layoutDetailIngredientMedia.setVisibility(View.GONE);

        if (rec == null) {
            layoutDetailRecipe.setVisibility(View.GONE);
            return;
        }

        layoutDetailRecipe.setVisibility(View.VISIBLE);

        // ======================================
        // 1. TIÊU ĐỀ CÔNG THỨC
        // ======================================

        tvDetailRecipeTitle.setText(rec.getTitle());

        // ======================================
        // 2. ẢNH BÌA CÔNG THỨC
        // ======================================

        RecipeMediaRenderer.bindCover(
                imgDetailRecipeCover,
                rec.getCoverImageUrl()
        );

        // ======================================
        // 3. THỜI GIAN NẤU
        // ======================================

        String timeUnit = rec.getCookingTimeUnit() != null
                ? rec.getCookingTimeUnit()
                : "phút";

        UiText.set(
                tvDetailCookingTime,
                R.string.ui_1_s_2_s_4,
                rec.getCookingTime(),
                timeUnit
        );

        // ======================================
        // 4. KHẨU PHẦN
        // ======================================

        String servStr = rec.getServingsTo() > 0
                ? rec.getServings() + " - " + rec.getServingsTo()
                : String.valueOf(rec.getServings());

        UiText.set(
                tvDetailServings,
                R.string.ui_1_s_nguoi,
                servStr
        );

        // ======================================
        // 5. ĐỘ KHÓ
        // ======================================

        String difficulty = rec.getDifficulty() != null
                ? rec.getDifficulty()
                : "Dễ";

        UiText.set(
                tvDetailDifficulty,
                R.string.ui_1_s_3,
                difficulty
        );

        // ======================================
        // 6. DANH SÁCH NGUYÊN LIỆU
        // ======================================

        if (rec.getIngredients() != null) {

            StringBuilder sb = new StringBuilder();

            for (Post.Ingredient ing : rec.getIngredients()) {

                if (ing == null) {
                    continue;
                }

                sb.append("• ")
                        .append(ing.getName())
                        .append(": ")
                        .append(ing.getAmount())
                        .append(" ")
                        .append(ing.getUnit())
                        .append("\n");
            }

            tvDetailIngredientsList.setText(
                    sb.toString().trim()
            );
        }

        // ======================================
        // 7. MEDIA MINH HỌA NGUYÊN LIỆU
        // ======================================

        RecipeMediaRenderer.render(
                layoutDetailIngredientMedia,
                rec.getIngredientMedia()
        );

        // ======================================
        // 8. CÁC BƯỚC THỰC HIỆN
        // ======================================

        if (rec.getSteps() != null) {

            float density = getResources()
                    .getDisplayMetrics().density;

            for (Post.Step step : rec.getSteps()) {

                if (step == null) {
                    continue;
                }

                // Nội dung hướng dẫn của bước
                TextView tvStep = new TextView(this);

                UiText.set(
                        tvStep,
                        R.string.ui_buoc_1_s_2_s,
                        step.getStepNumber(),
                        step.getInstruction()
                );

                tvStep.setTextColor(
                        Color.parseColor("#2D3748")
                );

                tvStep.setTextSize(14);

                tvStep.setTypeface(
                        null,
                        Typeface.BOLD
                );

                tvStep.setPadding(
                        0,
                        Math.round(10 * density),
                        0,
                        Math.round(4 * density)
                );

                layoutDetailStepsContainer.addView(
                        tvStep,
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                );

                // Tạo vùng media riêng cho từng bước
                LinearLayout stepMediaContainer =
                        new LinearLayout(this);

                stepMediaContainer.setOrientation(
                        LinearLayout.VERTICAL
                );

                LinearLayout.LayoutParams mediaParams =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        );

                mediaParams.setMargins(
                        0,
                        Math.round(4 * density),
                        0,
                        Math.round(12 * density)
                );

                layoutDetailStepsContainer.addView(
                        stepMediaContainer,
                        mediaParams
                );

                // Hiển thị ảnh/video của bước
                RecipeMediaRenderer.renderStep(
                        stepMediaContainer,
                        step
                );
            }
        }
    }

    // ==========================================
    // PHÂN LOẠI VÀ HIỂN THỊ NỘI DUNG BÀI VIẾT
    // ==========================================

    private void bindPostContent() {

        if (post == null) {
            return;
        }

        boolean isRecipe =
                "RECIPE".equalsIgnoreCase(post.getPostType());

        if (isRecipe) {

            // Ẩn nội dung Regular
            rvFullMediaList.setVisibility(View.GONE);
            rvFullMediaList.setAdapter(null);
            fullMediaAdapter = null;

            // Hiển thị nội dung Recipe
            bindRecipeContent(
                    post.getRecipeDetails()
            );

        } else {

            // Xóa và ẩn nội dung Recipe
            bindRecipeContent(null);

            // Hiển thị nội dung Regular
            if (post.getMediaList() != null
                    && !post.getMediaList().isEmpty()) {

                rvFullMediaList.setVisibility(View.VISIBLE);

                rvFullMediaList.setLayoutManager(
                        new LinearLayoutManager(this)
                );

                fullMediaAdapter = new FullMediaAdapter(
                        this,
                        post.getMediaList(),
                        post
                );

                rvFullMediaList.setAdapter(
                        fullMediaAdapter
                );

            } else {

                rvFullMediaList.setVisibility(View.GONE);
                rvFullMediaList.setAdapter(null);
                fullMediaAdapter = null;
            }
        }
    }


    private void finishWithResult() {

        if (isSaveRequestPending || isLikeRequestPending) {

            Toast.makeText(
                    this,
                    "Đang xử lý thao tác bài viết, vui lòng chờ",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (post != null) {

            Intent intent = new Intent();

            intent.putExtra("POST_ID", post.getPostId());

            intent.putExtra(
                    "NEW_COMMENT_COUNT",
                    post.getCommentCount()
            );

            intent.putExtra(
                    "NEW_LIKE_COUNT",
                    post.getLikeCount()
            );

            intent.putExtra(
                    "IS_LIKED",
                    post.isLiked()
            );

            intent.putExtra(
                    "IS_SAVED",
                    post.isSaved()
            );

            setResult(RESULT_OK, intent);
        }

        finish();
    }



    private void handleBack() {
        finishWithResult();
    }

    // ==========================================
    // XỬ LÝ SAVE / UNSAVE BÀI VIẾT
    // ==========================================

    private void updateHeaderSaveUI() {

        if (post == null
                || imgHeaderSave == null
                || btnHeaderSave == null) {
            return;
        }

        imgHeaderSave.clearColorFilter();

        imgHeaderSave.setImageResource(
                post.isSaved()
                        ? R.drawable.save_icon_filled
                        : R.drawable.save_icon
        );

        btnHeaderSave.setContentDescription(
                post.isSaved()
                        ? "Bỏ lưu bài viết"
                        : "Lưu bài viết"
        );

        btnHeaderSave.setEnabled(
                !isSaveRequestPending && !isDetailLoading
        );
    }

    private void togglePostSave() {

        if (post == null
                || isSaveRequestPending
                || isDetailLoading) {
            return;
        }

        boolean targetSaved = !post.isSaved();

        isSaveRequestPending = true;

        updateHeaderSaveUI();

        ApiService apiService =
                ApiClient.getAuthenticatedClient(this)
                        .create(ApiService.class);

        Call<Void> call = targetSaved
                ? apiService.savePost(post.getPostId())
                : apiService.unsavePost(post.getPostId());

        call.enqueue(new Callback<Void>() {

            @Override
            public void onResponse(
                    Call<Void> call,
                    Response<Void> response
            ) {

                isSaveRequestPending = false;

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (response.isSuccessful()) {

                    post.setSaved(targetSaved);

                    Toast.makeText(
                            PostDetailActivity.this,
                            targetSaved
                                    ? "Đã lưu bài viết"
                                    : "Đã bỏ lưu bài viết",
                            Toast.LENGTH_SHORT
                    ).show();

                } else {

                    Toast.makeText(
                            PostDetailActivity.this,
                            "Không thể thực hiện thao tác lưu bài viết",
                            Toast.LENGTH_SHORT
                    ).show();
                }

                updateHeaderSaveUI();
                refreshDetailIfNeeded();
            }

            @Override
            public void onFailure(
                    Call<Void> call,
                    Throwable t
            ) {

                isSaveRequestPending = false;

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                updateHeaderSaveUI();

                Toast.makeText(
                        PostDetailActivity.this,
                        "Lỗi kết nối máy chủ",
                        Toast.LENGTH_SHORT
                ).show();
                refreshDetailIfNeeded();
            }
        });
    }


    private void updateHeaderLikeUI() {

        if (post == null) {
            return;
        }

        if (imgHeaderLike != null) {

            imgHeaderLike.clearColorFilter();

            imgHeaderLike.setImageResource(
                    post.isLiked()
                            ? R.drawable.heart_red
                            : R.drawable.heart
            );
        }

        if (tvHeaderLikeCount != null) {

            tvHeaderLikeCount.setText(
                    String.valueOf(
                            post.getLikeCount()
                    )
            );
        }
    }
    @Override
    protected void onDestroy() {

        if (detailCall != null) {
            detailCall.cancel();
            detailCall = null;
        }

        super.onDestroy();
    }
    @Override
    public void onCommentCountChanged(int postId, int newCount) {
        if (post != null && post.getPostId() == postId) {
            post.setCommentCount(newCount);
            if (tvHeaderCommentCount != null) {
                tvHeaderCommentCount.setText(String.valueOf(newCount));
            }
        }
    }

    @Override
    public void onMediaCommentCountChanged(int mediaId, int newCount) {
        if (fullMediaAdapter != null) {
            fullMediaAdapter.updateMediaCommentCount(mediaId, newCount);
        }
    }
}
