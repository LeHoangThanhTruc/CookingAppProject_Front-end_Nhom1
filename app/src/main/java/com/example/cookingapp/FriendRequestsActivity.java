package com.example.cookingapp;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FriendRequestsActivity extends AppCompatActivity
        implements FriendRequestAdapter.OnFriendRequestActionListener {

    private TextView btnReceived;
    private TextView btnSent;
    private Button btnRetry;

    private View indicatorReceived;
    private View indicatorSent;

    private TextView tvCount;
    private TextView tvEmpty;

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private LinearLayout emptyLayout;

    private FriendRequestAdapter adapter;
    private ApiService api;

    // true: Đã nhận
    // false: Đã gửi
    private boolean receivedMode = true;

    private boolean actionPending = false;
    private int loadGeneration = 0;

    private String accountToken;

    private Call<List<ApiService.FriendRequestItem>> loadCall;


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_friend_requests);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        if (savedInstanceState != null) {
            receivedMode = savedInstanceState.getBoolean(
                    "RECEIVED_MODE",
                    true
            );
        }

        initViews();
        setupRecyclerView();
        setupEvents();

        api = ApiClient.getAuthenticatedClient(this)
                .create(ApiService.class);

        updateTabUI();
    }


    // 1. Ánh xạ giao diện
    private void initViews() {

        btnReceived = findViewById(
                R.id.btnReceivedRequests
        );

        btnSent = findViewById(
                R.id.btnSentRequests
        );
        indicatorReceived = findViewById(
                R.id.indicatorReceived
        );

        indicatorSent = findViewById(
                R.id.indicatorSent
        );
        btnRetry = findViewById(
                R.id.btnRetryFriendRequests
        );

        tvCount = findViewById(
                R.id.tvFriendRequestCount
        );

        tvEmpty = findViewById(
                R.id.tvEmptyFriendRequests
        );

        recyclerView = findViewById(
                R.id.rvFriendRequests
        );

        progressBar = findViewById(
                R.id.progressFriendRequests
        );

        emptyLayout = findViewById(
                R.id.layoutEmptyFriendRequests
        );
    }


    // 2. Khởi tạo RecyclerView
    private void setupRecyclerView() {

        adapter = new FriendRequestAdapter(
                this,
                this
        );

        recyclerView.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerView.setAdapter(adapter);
    }


    // 3. Xử lý sự kiện
    private void setupEvents() {

        findViewById(R.id.btnBackFriendRequests)
                .setOnClickListener(v -> finish());

        btnReceived.setOnClickListener(
                v -> switchTab(true)
        );

        btnSent.setOnClickListener(
                v -> switchTab(false)
        );

        btnRetry.setOnClickListener(
                v -> loadFriendRequests()
        );
    }


    // 4. Tự tải lại khi quay về Activity
    @Override
    protected void onResume() {

        super.onResume();

        if (api == null || isFinishing()) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        accountToken = SessionManager.getAccessToken(this);

        if (!actionPending) {
            loadFriendRequests();
        }
    }


    // 5. Chuyển đổi tab
    private void switchTab(boolean received) {

        if (actionPending || receivedMode == received) {
            return;
        }

        receivedMode = received;

        updateTabUI();
        loadFriendRequests();
    }

    //6.Hàm cập nhật tab
    // Cập nhật trạng thái hai tab
    private void updateTabUI() {

        styleTab(
                btnReceived,
                indicatorReceived,
                receivedMode
        );

        styleTab(
                btnSent,
                indicatorSent,
                !receivedMode
        );

        btnReceived.setEnabled(!actionPending);
        btnSent.setEnabled(!actionPending);
    }


    // Thay đổi màu chữ và đường gạch chân
    private void styleTab(
            TextView tab,
            View indicator,
            boolean selected) {

        if (selected) {

            tab.setTextColor(
                    Color.parseColor("#2E7D32")
            );

            indicator.setBackgroundColor(
                    Color.parseColor("#2E7D32")
            );

        } else {

            tab.setTextColor(
                    Color.parseColor("#757575")
            );

            indicator.setBackgroundColor(
                    Color.parseColor("#DDE3D8")
            );
        }
    }


    // 7. Kiểm tra callback còn hợp lệ không
    private boolean isCurrent(int request) {

        return request == loadGeneration
                && !isFinishing()
                && !isDestroyed()
                && Objects.equals(
                accountToken,
                SessionManager.getAccessToken(this)
        );
    }


    // 8. Tải danh sách lời mời
    private void loadFriendRequests() {

        if (api == null || actionPending || isFinishing()) {
            return;
        }

        final int request = ++loadGeneration;
        final boolean requestedMode = receivedMode;

        // Hủy request tải danh sách trước đó
        if (loadCall != null) {
            loadCall.cancel();
        }

        adapter.setItems(null, requestedMode);

        progressBar.setVisibility(View.VISIBLE);
        emptyLayout.setVisibility(View.GONE);
        recyclerView.setVisibility(View.GONE);

        tvCount.setText("Đang tải lời mời kết bạn...");

        if (requestedMode) {

            loadCall = api.getFriendRequests();

        } else {

            loadCall = api.getSentFriendRequests();
        }

        loadCall.enqueue(
                new Callback<List<ApiService.FriendRequestItem>>() {

                    @Override
                    public void onResponse(
                            Call<List<ApiService.FriendRequestItem>> call,
                            Response<List<ApiService.FriendRequestItem>> response) {

                        if (!isCurrent(request)) {
                            return;
                        }

                        progressBar.setVisibility(View.GONE);

                        if (response.code() == 401) {

                            SessionManager.redirectToLogin(
                                    FriendRequestsActivity.this
                            );

                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            showLoadError(
                                    ApiErrorUtils.message(
                                            response,
                                            "Không tải được lời mời kết bạn"
                                    )
                            );

                            return;
                        }

                        List<ApiService.FriendRequestItem> data =
                                response.body();

                        adapter.setItems(
                                data,
                                requestedMode
                        );

                        updateListUI(data.size());
                    }

                    @Override
                    public void onFailure(
                            Call<List<ApiService.FriendRequestItem>> call,
                            Throwable error) {

                        if (call.isCanceled()
                                || !isCurrent(request)) {
                            return;
                        }

                        showLoadError(
                                "Không thể kết nối đến máy chủ"
                        );
                    }
                });
    }


    // 9. Cập nhật danh sách và số lượng
    private void updateListUI(int count) {

        progressBar.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);

        if (receivedMode) {

            tvCount.setText(
                    count + " lời mời đã nhận"
            );

        } else {

            tvCount.setText(
                    count + " lời mời đã gửi"
            );
        }

        if (count == 0) {

            recyclerView.setVisibility(View.GONE);
            emptyLayout.setVisibility(View.VISIBLE);

            tvEmpty.setText(
                    receivedMode
                            ? "Không có lời mời đã nhận"
                            : "Không có lời mời đã gửi"
            );

        } else {

            emptyLayout.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }


    // 10. Hiển thị lỗi tải dữ liệu
    private void showLoadError(String errorMessage) {

        progressBar.setVisibility(View.GONE);
        recyclerView.setVisibility(View.GONE);

        emptyLayout.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.VISIBLE);

        tvCount.setText("Không tải được danh sách");

        tvEmpty.setText(errorMessage);
    }


    // 11. Chấp nhận lời mời
    @Override
    public void onAccept(ApiService.FriendRequestItem item) {

        if (!receivedMode || actionPending || item.id <= 0) {
            return;
        }

        executeFriendAction(
                api.acceptFriendRequest(item.id),
                "Đã chấp nhận lời mời kết bạn"
        );
    }


    // 12. Từ chối lời mời
    @Override
    public void onReject(ApiService.FriendRequestItem item) {

        if (!receivedMode || actionPending || item.id <= 0) {
            return;
        }

        executeFriendAction(
                api.rejectFriendRequest(item.id),
                "Đã từ chối lời mời kết bạn"
        );
    }


    // 13. Thu hồi lời mời
    @Override
    public void onCancel(ApiService.FriendRequestItem item) {

        if (receivedMode || actionPending || item.id <= 0) {
            return;
        }

        executeFriendAction(
                api.cancelFriendRequest(item.id),
                "Đã thu hồi lời mời kết bạn"
        );
    }


    // 14. Khóa hoặc mở các thao tác
    private void setActionPending(boolean pending) {

        actionPending = pending;

        adapter.setActionPending(pending);

        btnRetry.setEnabled(!pending);

        updateTabUI();
    }


    // 15. Hàm xử lý chung cho các API
    private <T> void executeFriendAction(
            Call<T> action,
            String successMessage) {

        if (actionPending || isFinishing()) {
            return;
        }

        final int request = ++loadGeneration;

        if (loadCall != null) {
            loadCall.cancel();
        }

        setActionPending(true);

        action.enqueue(new Callback<T>() {

            @Override
            public void onResponse(
                    Call<T> call,
                    Response<T> response) {

                if (!isCurrent(request)) {
                    return;
                }

                setActionPending(false);

                if (response.code() == 401) {

                    SessionManager.redirectToLogin(
                            FriendRequestsActivity.this
                    );

                    return;
                }

                if (response.isSuccessful()) {

                    message(successMessage);

                } else {

                    message(
                            ApiErrorUtils.message(
                                    response,
                                    "Không thực hiện được thao tác"
                            )
                    );
                }

                // Tải lại danh sách từ Backend
                loadFriendRequests();
            }

            @Override
            public void onFailure(
                    Call<T> call,
                    Throwable error) {

                if (!isCurrent(request)) {
                    return;
                }

                setActionPending(false);

                message(
                        "Không xác nhận được kết quả thao tác"
                );

                // Kiểm tra lại dữ liệu thực tế trên Backend
                loadFriendRequests();
            }
        });
    }


    private void message(String text) {

        Toast.makeText(
                this,
                text,
                Toast.LENGTH_SHORT
        ).show();
    }


    @Override
    protected void onSaveInstanceState(Bundle outState) {

        outState.putBoolean(
                "RECEIVED_MODE",
                receivedMode
        );

        super.onSaveInstanceState(outState);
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