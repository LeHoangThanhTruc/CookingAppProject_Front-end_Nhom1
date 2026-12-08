
package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SavedPostsActivity extends AppCompatActivity
        implements OnCommentCountChangeListener {

    private RecyclerView rvSavedPosts;

    private ProgressBar progressSavedPosts;

    private LinearLayout layoutSavedPostsEmpty;

    private TextView tvSavedPostsEmpty;
    private TextView tvSavedPostsHint;

    private Button btnRetrySavedPosts;

    private PostAdapter postAdapter;

    private ApiService apiService;

    private Call<FeedResponse> savedPostsCall;

    private int loadGeneration = 0;

    private final List<Post> postList = new ArrayList<>();

    // Nhận kết quả từ màn hình chi tiết bài viết
    private final ActivityResultLauncher<Intent> postDetailLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {

                        if (result.getResultCode() == Activity.RESULT_OK
                                && result.getData() != null
                                && postAdapter != null) {

                            Intent data = result.getData();

                            int postId = data.getIntExtra(
                                    "POST_ID", -1
                            );

                            int newCommentCount = data.getIntExtra(
                                    "NEW_COMMENT_COUNT", -1
                            );

                            int newLikeCount = data.getIntExtra(
                                    "NEW_LIKE_COUNT", -1
                            );

                            boolean isLiked = data.getBooleanExtra(
                                    "IS_LIKED", false
                            );

                            if (postId != -1) {

                                postAdapter.updatePostStats(
                                        postId,
                                        newCommentCount,
                                        newLikeCount,
                                        isLiked
                                );

                                if (data.hasExtra("IS_SAVED")) {

                                    boolean isSaved =
                                            data.getBooleanExtra(
                                                    "IS_SAVED", false
                                            );

                                    postAdapter.updatePostSavedState(
                                            postId,
                                            isSaved
                                    );

                                    if (!isSaved) {
                                        removeSavedPost(postId);
                                    }
                                }
                            }
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_saved_posts);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        initViews();

        setupRecyclerView();

        setupEvents();

        apiService =
                ApiClient.getAuthenticatedClient(this)
                        .create(ApiService.class);
    }

    private void initViews() {

        rvSavedPosts =
                findViewById(R.id.rvSavedPosts);

        progressSavedPosts =
                findViewById(R.id.progressSavedPosts);

        layoutSavedPostsEmpty =
                findViewById(R.id.layoutSavedPostsEmpty);

        tvSavedPostsEmpty =
                findViewById(R.id.tvSavedPostsEmpty);

        tvSavedPostsHint =
                findViewById(R.id.tvSavedPostsHint);

        btnRetrySavedPosts =
                findViewById(R.id.btnRetrySavedPosts);
    }

    private void setupRecyclerView() {

        rvSavedPosts.setLayoutManager(
                new LinearLayoutManager(this)
        );

        postAdapter = new PostAdapter(
                this,
                postList,
                postDetailLauncher
        );

        rvSavedPosts.setAdapter(postAdapter);

        // Nhận thông báo khi người dùng bỏ lưu
        postAdapter.setOnPostSaveChangedListener(
                (postId, isSaved) -> {

                    if (!isSaved) {
                        removeSavedPost(postId);
                    }
                }
        );
    }

    private void setupEvents() {

        findViewById(R.id.btnBackSavedPosts)
                .setOnClickListener(v -> finish());

        btnRetrySavedPosts.setOnClickListener(
                v -> loadSavedPosts()
        );
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (apiService == null || isFinishing()) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        loadSavedPosts();
    }

    // Lấy danh sách bài viết đã lưu từ Backend
    private void loadSavedPosts() {

        final int request = ++loadGeneration;

        if (savedPostsCall != null) {
            savedPostsCall.cancel();
        }

        progressSavedPosts.setVisibility(View.VISIBLE);

        layoutSavedPostsEmpty.setVisibility(View.GONE);

        rvSavedPosts.setVisibility(View.GONE);

        savedPostsCall = apiService.getSavedPosts();

        savedPostsCall.enqueue(new Callback<FeedResponse>() {

            @Override
            public void onResponse(
                    Call<FeedResponse> call,
                    Response<FeedResponse> response
            ) {

                if (!isCurrentRequest(request)) {
                    return;
                }

                progressSavedPosts.setVisibility(View.GONE);

                if (!response.isSuccessful()
                        || response.body() == null
                        || response.body().getData() == null) {

                    showLoadError();

                    return;
                }

                postList.clear();

                postList.addAll(
                        response.body().getData()
                );

                postAdapter.notifyDataSetChanged();

                updateEmptyState();
            }

            @Override
            public void onFailure(
                    Call<FeedResponse> call,
                    Throwable t
            ) {

                if (call.isCanceled()
                        || !isCurrentRequest(request)) {
                    return;
                }

                progressSavedPosts.setVisibility(View.GONE);

                showLoadError();
            }
        });
    }

    private boolean isCurrentRequest(int request) {

        return request == loadGeneration
                && !isFinishing()
                && !isDestroyed();
    }

    // Xóa bài viết khỏi danh sách sau khi bỏ lưu
    private void removeSavedPost(int postId) {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        for (int i = postList.size() - 1; i >= 0; i--) {

            if (postList.get(i).getPostId() == postId) {

                postList.remove(i);

                postAdapter.notifyItemRemoved(i);
            }
        }

        updateEmptyState();
    }

    private void updateEmptyState() {

        progressSavedPosts.setVisibility(View.GONE);

        btnRetrySavedPosts.setVisibility(View.GONE);

        if (postList.isEmpty()) {

            rvSavedPosts.setVisibility(View.GONE);

            layoutSavedPostsEmpty.setVisibility(View.VISIBLE);

            tvSavedPostsEmpty.setText(
                    "Bạn chưa lưu bài viết nào"
            );

            tvSavedPostsHint.setText(
                    "Nhấn biểu tượng lưu trên bài viết để xem lại tại đây."
            );

        } else {

            layoutSavedPostsEmpty.setVisibility(View.GONE);

            rvSavedPosts.setVisibility(View.VISIBLE);
        }
    }

    private void showLoadError() {

        rvSavedPosts.setVisibility(View.GONE);

        layoutSavedPostsEmpty.setVisibility(View.VISIBLE);

        tvSavedPostsEmpty.setText(
                "Không thể tải bài viết đã lưu"
        );

        tvSavedPostsHint.setText(
                "Vui lòng kiểm tra kết nối và thử lại."
        );

        btnRetrySavedPosts.setVisibility(View.VISIBLE);
    }

    @Override
    public void onCommentCountChanged(
            int postId,
            int newCount
    ) {

        if (postAdapter != null) {

            postAdapter.updateCommentCount(
                    postId,
                    newCount
            );
        }
    }

    public ActivityResultLauncher<Intent> getPostDetailLauncher() {

        return postDetailLauncher;
    }

    @Override
    protected void onDestroy() {

        loadGeneration++;

        if (savedPostsCall != null) {
            savedPostsCall.cancel();
        }

        super.onDestroy();
    }
}
