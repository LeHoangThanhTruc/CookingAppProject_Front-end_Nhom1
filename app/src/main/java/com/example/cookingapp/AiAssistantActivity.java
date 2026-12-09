package com.example.cookingapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AiAssistantActivity
        extends AppCompatActivity {

    private RecyclerView rvAiMessages;

    private EditText edtAiMessage;

    private ImageButton btnAiSend;

    private ImageButton btnAiNewChat;

    private View layoutAiLoading;

    private View btnAiSuggestFood;
    private View btnAiSuggestMenu;
    private View btnAiSuggestTips;

    private AiChatAdapter adapter;

    private ApiService aiApiService;

    private ApiService authenticatedApiService;

    private Call<AiModels.ChatResponse> activeCall;

    private Call<PostDetailResponse> activePostCall;

    private boolean isLoading = false;

    private boolean isOpeningRecipe = false;

    private long activityGeneration;

    // ==========================================
    // 1. KHỞI TẠO ACTIVITY
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        if (!AiChatSession.syncSession(this)) {

            SessionManager.redirectToLogin(this);

            return;
        }

        activityGeneration =
                AiChatSession.getGeneration();

        setContentView(R.layout.activity_ai_assistant);

        getWindow().setSoftInputMode(
                WindowManager.LayoutParams
                        .SOFT_INPUT_ADJUST_RESIZE
        );

        bindViews();

        setupWindowInsets();

        setupApi();

        setupRecyclerView();

        setupListeners();

        renderMessages();

        updateSendButton();
    }

    // ==========================================
    // 2. ÁNH XẠ GIAO DIỆN
    // ==========================================

    private void bindViews() {

        rvAiMessages = findViewById(
                R.id.rvAiMessages
        );

        edtAiMessage = findViewById(
                R.id.edtAiMessage
        );

        btnAiSend = findViewById(
                R.id.btnAiSend
        );

        btnAiNewChat = findViewById(
                R.id.btnAiNewChat
        );

        layoutAiLoading = findViewById(
                R.id.layoutAiLoading
        );

        btnAiSuggestFood = findViewById(
                R.id.btnAiSuggestFood
        );

        btnAiSuggestMenu = findViewById(
                R.id.btnAiSuggestMenu
        );

        btnAiSuggestTips = findViewById(
                R.id.btnAiSuggestTips
        );
    }

    // ==========================================
    // 3. XỬ LÝ SYSTEM BAR VÀ BÀN PHÍM
    // ==========================================

    private void setupWindowInsets() {

        View root = findViewById(R.id.aiRoot);

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets bars = windowInsets.getInsets(
                            WindowInsetsCompat.Type
                                    .systemBars()
                    );

                    Insets keyboard = windowInsets.getInsets(
                            WindowInsetsCompat.Type.ime()
                    );

                    view.setPadding(
                            bars.left,
                            bars.top,
                            bars.right,
                            Math.max(
                                    bars.bottom,
                                    keyboard.bottom
                            )
                    );

                    return windowInsets;
                }
        );

        ViewCompat.requestApplyInsets(root);
    }

    // ==========================================
    // 4. KHỞI TẠO API
    // ==========================================

    private void setupApi() {

        aiApiService = ApiClient.getAiClient(this)
                .create(ApiService.class);

        authenticatedApiService =
                ApiClient.getAuthenticatedClient(this)
                        .create(ApiService.class);
    }

    // ==========================================
    // 5. KHỞI TẠO RECYCLERVIEW
    // ==========================================

    private void setupRecyclerView() {

        LinearLayoutManager layoutManager =
                new LinearLayoutManager(this);

        rvAiMessages.setLayoutManager(layoutManager);

        adapter = new AiChatAdapter(
                this::openRecipeDetail
        );

        rvAiMessages.setAdapter(adapter);

        rvAiMessages.setItemAnimator(null);
    }

    // ==========================================
    // 6. XỬ LÝ SỰ KIỆN GIAO DIỆN
    // ==========================================

    private void setupListeners() {

        findViewById(R.id.btnAiBack)
                .setOnClickListener(v -> finish());

        btnAiNewChat.setOnClickListener(
                v -> confirmNewConversation()
        );

        btnAiSend.setOnClickListener(v -> {

            String message =
                    edtAiMessage.getText()
                            .toString()
                            .trim();

            sendMessage(message);
        });

        edtAiMessage.addTextChangedListener(
                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {
                        updateSendButton();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        btnAiSuggestFood.setOnClickListener(v -> {

            fillQuestion(
                    "Mình có những nguyên liệu sau: "
            );
        });

        btnAiSuggestMenu.setOnClickListener(v -> {

            fillQuestion(
                    "Gợi ý thực đơn cho mình trong ngày hôm nay."
            );
        });

        btnAiSuggestTips.setOnClickListener(v -> {

            fillQuestion(
                    "Hãy chia sẻ một số mẹo nấu ăn hữu ích."
            );
        });
    }

    private void fillQuestion(String question) {

        if (isLoading) {
            return;
        }

        edtAiMessage.setText(question);

        edtAiMessage.setSelection(
                edtAiMessage.getText().length()
        );

        edtAiMessage.requestFocus();
    }

    // ==========================================
    // 7. CẬP NHẬT NÚT GỬI
    // ==========================================

    private void updateSendButton() {

        String message = edtAiMessage.getText()
                .toString()
                .trim();

        btnAiSend.setEnabled(
                !message.isEmpty() && !isLoading
        );
    }

    private void setLoading(boolean loading) {

        isLoading = loading;

        layoutAiLoading.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnAiSuggestFood.setEnabled(!loading);
        btnAiSuggestMenu.setEnabled(!loading);
        btnAiSuggestTips.setEnabled(!loading);

        updateSendButton();
    }

    // ==========================================
    // 8. HIỂN THỊ DANH SÁCH TIN NHẮN
    // ==========================================

    private void renderMessages() {

        List<AiModels.ChatItem> displayMessages =
                new ArrayList<>();

        // Tin nhắn chào chỉ hiển thị trên giao diện,
        // không gửi sang Gemini trong history.

        displayMessages.add(
                new AiModels.ChatItem(
                        "assistant",
                        "Xin chào! Mình là Panda AI.\n\n"
                                + "Mình có thể giúp bạn:\n"
                                + "• Gợi ý món ăn từ nguyên liệu có sẵn.\n"
                                + "• Lên thực đơn hằng ngày.\n"
                                + "• Giải đáp các câu hỏi về nấu ăn.\n\n"
                                + "Hôm nay bạn muốn nấu món gì?",
                        null
                )
        );

        displayMessages.addAll(
                AiChatSession.getMessages()
        );

        adapter.submitMessages(displayMessages);

        rvAiMessages.post(() -> {

            if (adapter.getItemCount() > 0) {

                rvAiMessages.scrollToPosition(
                        adapter.getItemCount() - 1
                );
            }
        });
    }

    // ==========================================
    // 9. GỬI TIN NHẮN ĐẾN BACKEND
    // ==========================================

    private void sendMessage(String message) {

        if (message == null
                || message.trim().isEmpty()
                || isLoading) {
            return;
        }

        if (!AiChatSession.isCurrent(
                this,
                activityGeneration
        )) {
            finish();
            return;
        }

        if (message.length() > 2000) {

            showToast(
                    "Câu hỏi không được vượt quá 2000 ký tự."
            );

            return;
        }

        // Lấy history trước khi thêm câu hỏi mới.
        List<AiModels.Message> history =
                AiChatSession.getHistory();

        final long requestGeneration =
                AiChatSession.getGeneration();

        AiChatSession.addUserMessage(message);

        edtAiMessage.setText("");

        renderMessages();

        setLoading(true);

        AiModels.ChatRequest request =
                new AiModels.ChatRequest(
                        message,
                        history
                );

        activeCall = aiApiService.chatWithPanda(request);

        activeCall.enqueue(
                new Callback<AiModels.ChatResponse>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<AiModels.ChatResponse> call,
                            @NonNull Response<AiModels.ChatResponse> response
                    ) {

                        if (!isValidCallback(
                                call,
                                requestGeneration
                        )) {
                            return;
                        }

                        activeCall = null;

                        setLoading(false);

                        if (response.isSuccessful()
                                && response.body() != null
                                && "success".equals(
                                response.body().status
                        )
                                && response.body().reply != null) {

                            AiModels.ChatResponse result =
                                    response.body();

                            AiChatSession.addAssistantMessage(
                                    result.reply,
                                    result.recipes
                            );

                            renderMessages();

                        } else {

                            if (response.code() == 401) {
                                finish();
                                return;
                            }

                            restoreQuestion(message);

                            showToast(
                                    getErrorMessage(response)
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<AiModels.ChatResponse> call,
                            @NonNull Throwable throwable
                    ) {

                        if (call.isCanceled()) {
                            return;
                        }

                        if (!isValidCallback(
                                call,
                                requestGeneration
                        )) {
                            return;
                        }

                        activeCall = null;

                        setLoading(false);

                        restoreQuestion(message);

                        showToast(
                                "Không thể kết nối Panda AI. "
                                        + "Vui lòng thử lại."
                        );
                    }
                }
        );
    }

    private boolean isValidCallback(
            Call<AiModels.ChatResponse> call,
            long requestGeneration
    ) {

        return !isFinishing()
                && !isDestroyed()
                && activeCall == call
                && AiChatSession.isCurrent(
                this,
                requestGeneration
        );
    }

    private void restoreQuestion(String message) {

        AiChatSession.removeLastUserMessage(message);

        renderMessages();

        if (edtAiMessage.getText()
                .toString().trim().isEmpty()) {

            edtAiMessage.setText(message);

            edtAiMessage.setSelection(
                    edtAiMessage.getText().length()
            );
        }
    }

    // ==========================================
    // 10. XỬ LÝ LỖI BACKEND
    // ==========================================

    private String getErrorMessage(Response<?> response) {

        try {

            if (response.errorBody() != null) {

                String errorBody =
                        response.errorBody().string();

                JSONObject json =
                        new JSONObject(errorBody);

                String detail =
                        json.optString("detail", "");

                if (!detail.isEmpty()
                        && !detail.startsWith("[")) {

                    return detail;
                }
            }

        } catch (Exception ignored) {
        }

        switch (response.code()) {

            case 429:
                return "Bạn gửi câu hỏi quá nhanh. "
                        + "Vui lòng thử lại sau.";

            case 503:
                return "Panda AI hiện chưa thể trả lời. "
                        + "Vui lòng thử lại sau.";

            case 422:
                return "Nội dung câu hỏi không hợp lệ.";

            default:
                return "Đã xảy ra lỗi. Vui lòng thử lại.";
        }
    }

    // ==========================================
    // 11. TẠO CUỘC TRÒ CHUYỆN MỚI
    // ==========================================

    private void confirmNewConversation() {

        if (AiChatSession.getMessages().isEmpty()) {

            edtAiMessage.setText("");

            return;
        }

        new AlertDialog.Builder(this)

                .setTitle("Cuộc trò chuyện mới")

                .setMessage(
                        "Bạn có muốn xóa nội dung trò chuyện "
                                + "hiện tại và bắt đầu lại không?"
                )

                .setNegativeButton("Hủy", null)

                .setPositiveButton(
                        "Tạo mới",
                        (dialog, which) ->
                                startNewConversation()
                )

                .show();
    }

    private void startNewConversation() {

        if (activeCall != null) {

            activeCall.cancel();

            activeCall = null;
        }

        if (activePostCall != null) {

            activePostCall.cancel();

            activePostCall = null;
        }

        isOpeningRecipe = false;

        AiChatSession.newConversation();

        activityGeneration =
                AiChatSession.getGeneration();

        edtAiMessage.setText("");

        setLoading(false);

        renderMessages();
    }

    // ==========================================
    // 12. MỞ CHI TIẾT CÔNG THỨC
    // ==========================================

    private void openRecipeDetail(
            AiModels.RecipeSuggestion recipe
    ) {

        if (recipe == null || isOpeningRecipe) {
            return;
        }

        if (!AiChatSession.isCurrent(
                this,
                activityGeneration
        )) {
            finish();
            return;
        }

        if (recipe.isCatalog()) {

            if (recipe.recipeId <= 0) {
                return;
            }

            startActivity(
                    CatalogRecipeDetailActivity.createIntent(
                            this,
                            recipe.recipeId
                    )
            );

        } else if (recipe.isSocial()) {

            openSocialRecipe(recipe);
        }
    }

    private void openSocialRecipe(
            AiModels.RecipeSuggestion recipe
    ) {

        if (recipe.postId == null
                || recipe.postId <= 0) {

            showToast("Công thức không hợp lệ.");

            return;
        }

        isOpeningRecipe = true;

        final long requestGeneration =
                AiChatSession.getGeneration();

        activePostCall =
                authenticatedApiService.getPostDetail(
                        recipe.postId,
                        SessionManager.getCurrentUserId(this)
                );

        activePostCall.enqueue(
                new Callback<PostDetailResponse>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<PostDetailResponse> call,
                            @NonNull Response<PostDetailResponse> response
                    ) {

                        if (!isValidPostCallback(
                                call,
                                requestGeneration
                        )) {
                            return;
                        }

                        activePostCall = null;

                        isOpeningRecipe = false;

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().getPost() != null) {

                            Post post =
                                    response.body().getPost();

                            String privacy =
                                    post.getPrivacy();

                            boolean allowedType =
                                    "RECIPE".equalsIgnoreCase(
                                            post.getPostType()
                                    );

                            boolean allowedPrivacy =
                                    "PUBLIC".equalsIgnoreCase(privacy)
                                            || "FRIENDS".equalsIgnoreCase(privacy);

                            if (!allowedType
                                    || !allowedPrivacy
                                    || post.getRecipeDetails() == null) {

                                showToast(
                                        "Công thức không còn khả dụng."
                                );

                                return;
                            }

                            Intent intent = new Intent(
                                    AiAssistantActivity.this,
                                    PostDetailActivity.class
                            );

                            intent.putExtra(
                                    "POST_DATA",
                                    post
                            );

                            startActivity(intent);

                        } else {

                            showToast(
                                    "Công thức không tồn tại "
                                            + "hoặc bạn không có quyền xem."
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<PostDetailResponse> call,
                            @NonNull Throwable throwable
                    ) {

                        if (call.isCanceled()
                                || !isValidPostCallback(
                                call,
                                requestGeneration
                        )) {
                            return;
                        }

                        activePostCall = null;

                        isOpeningRecipe = false;

                        showToast(
                                "Không thể tải chi tiết công thức."
                        );
                    }
                }
        );
    }

    private boolean isValidPostCallback(
            Call<PostDetailResponse> call,
            long requestGeneration
    ) {

        return !isFinishing()
                && !isDestroyed()
                && activePostCall == call
                && AiChatSession.isCurrent(
                this,
                requestGeneration
        );
    }

    // ==========================================
    // 13. QUẢN LÝ VÒNG ĐỜI ACTIVITY
    // ==========================================

    @Override
    protected void onResume() {

        super.onResume();

        if (adapter == null) {
            return;
        }

        if (!AiChatSession.isCurrent(
                this,
                activityGeneration
        )) {

            finish();

            return;
        }

        renderMessages();
    }

    @Override
    protected void onDestroy() {

        if (activeCall != null) {

            activeCall.cancel();

            if (AiChatSession.isCurrent(
                    this,
                    activityGeneration
            )) {

                AiChatSession.removePendingUserMessage();
            }

            activeCall = null;
        }

        if (activePostCall != null) {

            activePostCall.cancel();

            activePostCall = null;
        }

        super.onDestroy();
    }

    private void showToast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}

