package com.example.cookingapp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
public class Frame27FriendsActivity extends AppCompatActivity {

    public static final String EXTRA_PROFILE_USER_ID =
            "PROFILE_USER_ID";

    public static final String EXTRA_PROFILE_NAME =
            "PROFILE_NAME";

    private int profileUserId;

    private EditText edtSearch;
    private TextView btnClearSearch;

    private boolean actionPending = false;
    private boolean isLoading = false;
    private boolean loadFailed = false;

    private ApiService api;
    private FriendAdapter adapter;

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private LinearLayout emptyLayout;

    private TextView tvOwner;
    private TextView tvCount;
    private TextView tvEmpty;

    private Button btnRetry;

    private int loadGeneration = 0;

    private Call<List<ApiService.FriendItem>> loadCall;


    // Tạo Intent mở danh sách bạn bè của một người
    public static Intent createIntent(
            Context context,
            int profileUserId,
            String profileName) {

        return new Intent(
                context,
                Frame27FriendsActivity.class
        )
                .putExtra(
                        EXTRA_PROFILE_USER_ID,
                        profileUserId
                )
                .putExtra(
                        EXTRA_PROFILE_NAME,
                        profileName
                );
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_frame_27_friends);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        profileUserId = getIntent().getIntExtra(
                EXTRA_PROFILE_USER_ID,
                0
        );

        String profileName = getIntent().getStringExtra(
                EXTRA_PROFILE_NAME
        );

        initViews();
        setupRecyclerView();
        setupEvents();

        api = ApiClient.getAuthenticatedClient(this)
                .create(ApiService.class);

        if (profileUserId > 0) {

            tvOwner.setText(
                    profileName == null
                            ? "Danh sách bạn bè"
                            : "Bạn bè của " + profileName
            );

        } else {

            tvOwner.setText("Bạn bè của bạn");
        }
    }


    // 1. Ánh xạ giao diện
    private void initViews() {

        recyclerView = findViewById(R.id.rvFriends);

        progressBar = findViewById(R.id.progressFriends);

        emptyLayout = findViewById(
                R.id.layoutEmptyFriends
        );

        tvOwner = findViewById(R.id.tvFriendsOwner);

        tvCount = findViewById(R.id.tvFriendsCount);

        tvEmpty = findViewById(R.id.tvEmptyFriends);

        btnRetry = findViewById(R.id.btnRetryFriends);
        edtSearch = findViewById(R.id.edtSearchFriends);

        btnClearSearch = findViewById(
                R.id.btnClearFriendSearch
        );
    }


    // 2. Khởi tạo RecyclerView
    private void setupRecyclerView() {

        adapter = new FriendAdapter(
                this,
                profileUserId == 0,
                this::confirmRemoveFriend
        );

        recyclerView.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerView.setAdapter(adapter);
    }


    // 3. Xử lý sự kiện
    private void setupEvents() {

        findViewById(R.id.btnBackFriends)
                .setOnClickListener(v -> finish());

        btnRetry.setOnClickListener(
                v -> loadFriends()
        );

        // Xóa nội dung tìm kiếm
        btnClearSearch.setOnClickListener(
                v -> edtSearch.setText("")
        );

        // Tìm kiếm ngay khi nhập
        edtSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count) {

                String query = s.toString();

                btnClearSearch.setVisibility(
                        query.isEmpty()
                                ? View.GONE
                                : View.VISIBLE
                );

                adapter.filter(query);

                if (!isLoading && !loadFailed) {
                    updateListUI(adapter.getItemCount());
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }


    // 4. Tải lại danh sách khi quay về Activity
    @Override
    protected void onResume() {

        super.onResume();

        if (api == null || isFinishing()) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        loadFriends();
    }


    // 5. Kiểm tra callback còn hợp lệ
    private boolean isCurrent(
            int request,
            String requestToken) {

        return request == loadGeneration
                && !isFinishing()
                && !isDestroyed()
                && Objects.equals(
                requestToken,
                SessionManager.getAccessToken(this)
        );
    }


    // 6. Tải danh sách bạn bè
    private void loadFriends() {

        if (api == null || isFinishing() || actionPending) {
            return;
        }

        isLoading = true;
        loadFailed = false;

        final int request = ++loadGeneration;

        final String requestToken =
                SessionManager.getAccessToken(this);

        // Hủy request tải trước đó
        if (loadCall != null) {
            loadCall.cancel();
        }

        adapter.setItems(null);

        progressBar.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
        emptyLayout.setVisibility(View.GONE);

        tvCount.setText("Đang tải danh sách bạn bè...");

        // Có ID: lấy danh sách bạn bè của người được xem
        if (profileUserId > 0) {

            loadCall = api.getProfileFriends(
                    profileUserId
            );

        } else {

            // Không có ID: lấy danh sách của mình
            loadCall = api.getFriends();
        }

        loadCall.enqueue(
                new Callback<List<ApiService.FriendItem>>() {

                    @Override
                    public void onResponse(
                            Call<List<ApiService.FriendItem>> call,
                            Response<List<ApiService.FriendItem>> response) {

                        if (!isCurrent(request, requestToken)) {
                            return;
                        }

                        progressBar.setVisibility(View.GONE);

                        if (response.code() == 401) {

                            SessionManager.redirectToLogin(
                                    Frame27FriendsActivity.this
                            );

                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            showLoadError(
                                    ApiErrorUtils.message(
                                            response,
                                            "Không tải được danh sách bạn bè"
                                    )
                            );

                            return;
                        }

                        List<ApiService.FriendItem> data =
                                response.body();

                        adapter.setItems(data);

                        isLoading = false;
                        loadFailed = false;

                        updateListUI(adapter.getItemCount());
                    }

                    @Override
                    public void onFailure(
                            Call<List<ApiService.FriendItem>> call,
                            Throwable error) {

                        if (call.isCanceled()
                                || !isCurrent(
                                request,
                                requestToken
                        )) {

                            return;
                        }

                        showLoadError(
                                "Không thể kết nối đến máy chủ"
                        );
                    }
                });
    }


    // 7. Cập nhật giao diện
    private void updateListUI(int count) {

        isLoading = false;
        loadFailed = false;

        progressBar.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);

        int total = adapter.getTotalCount();

        String query = edtSearch.getText()
                .toString()
                .trim();

        if (query.isEmpty()) {

            tvCount.setText(total + " người bạn");

        } else {

            tvCount.setText(
                    count + "/" + total + " người bạn"
            );
        }

        if (count == 0) {

            recyclerView.setVisibility(View.GONE);
            emptyLayout.setVisibility(View.VISIBLE);

            if (total == 0) {

                tvEmpty.setText("Chưa có bạn bè");

            } else {

                tvEmpty.setText(
                        "Không tìm thấy bạn bè"
                );
            }

        } else {

            emptyLayout.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private void confirmRemoveFriend(
            ApiService.FriendItem friend) {

        if (profileUserId != 0
                || actionPending
                || isLoading
                || friend.id <= 0) {

            return;
        }

        String friendName =
                ProfileActivitySupport.valueOrFallback(
                        friend.full_name,
                        friend.username
                );

        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle("Hủy kết bạn")
                        .setMessage(
                                "Bạn có chắc muốn hủy kết bạn với "
                                        + friendName + " không?"
                        )
                        .setNegativeButton(
                                "Quay lại",
                                (d, which) -> d.dismiss()
                        )
                        .setPositiveButton(
                                "Hủy kết bạn",
                                (d, which) -> removeFriend(friend)
                        )
                        .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setTextColor(
                        android.graphics.Color.parseColor("#D32F2F")
                );
    }

    private void removeFriend(
            ApiService.FriendItem friend) {

        if (profileUserId != 0
                || actionPending
                || isLoading
                || api == null
                || friend.id <= 0) {

            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        final String requestToken =
                SessionManager.getAccessToken(this);

        actionPending = true;

        adapter.setActionPending(true);

        api.removeFriend(friend.id)
                .enqueue(new Callback<Void>() {

                    @Override
                    public void onResponse(
                            Call<Void> call,
                            Response<Void> response) {

                        if (isFinishing()
                                || isDestroyed()
                                || !Objects.equals(
                                requestToken,
                                SessionManager.getAccessToken(
                                        Frame27FriendsActivity.this
                                )
                        )) {

                            return;
                        }

                        actionPending = false;

                        adapter.setActionPending(false);

                        if (response.code() == 401) {

                            SessionManager.redirectToLogin(
                                    Frame27FriendsActivity.this
                            );

                            return;
                        }

                        if (response.isSuccessful()) {

                            // Chỉ xóa khi Backend xác nhận
                            adapter.removeFriendById(friend.id);

                            updateListUI(
                                    adapter.getItemCount()
                            );

                            Toast.makeText(
                                    Frame27FriendsActivity.this,
                                    "Đã hủy kết bạn",
                                    Toast.LENGTH_SHORT
                            ).show();

                        } else {

                            Toast.makeText(
                                    Frame27FriendsActivity.this,
                                    ApiErrorUtils.message(
                                            response,
                                            "Không thể hủy kết bạn"
                                    ),
                                    Toast.LENGTH_SHORT
                            ).show();

                            // Quan hệ có thể đã thay đổi
                            if (response.code() == 404) {
                                loadFriends();
                            }
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<Void> call,
                            Throwable error) {

                        if (isFinishing()
                                || isDestroyed()
                                || !Objects.equals(
                                requestToken,
                                SessionManager.getAccessToken(
                                        Frame27FriendsActivity.this
                                )
                        )) {

                            return;
                        }

                        actionPending = false;

                        adapter.setActionPending(false);

                        Toast.makeText(
                                Frame27FriendsActivity.this,
                                "Không thể xác nhận kết quả hủy kết bạn",
                                Toast.LENGTH_SHORT
                        ).show();

                        // Tải lại để kiểm tra trạng thái thật
                        loadFriends();
                    }
                });
    }
    // 8. Hiển thị lỗi
    private void showLoadError(String errorMessage) {
        isLoading = false;
        loadFailed = true;

        progressBar.setVisibility(View.GONE);
        recyclerView.setVisibility(View.GONE);

        emptyLayout.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.VISIBLE);

        tvCount.setText("Không tải được danh sách");

        tvEmpty.setText(errorMessage);
    }


    @Override
    protected void onDestroy() {

        ++loadGeneration;

        if (loadCall != null) {
            loadCall.cancel();
        }

        super.onDestroy();
    }
}