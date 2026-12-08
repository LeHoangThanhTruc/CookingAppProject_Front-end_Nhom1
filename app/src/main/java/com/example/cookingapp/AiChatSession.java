
package com.example.cookingapp;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class AiChatSession {

    private static final int MAX_HISTORY_MESSAGES = 12;

    private static final int MAX_DISPLAY_MESSAGES = 100;

    private static final List<AiModels.ChatItem> messages =
            new ArrayList<>();

    private static String sessionToken;

    private static int sessionUserId = 0;

    private static long generation = 0;

    private AiChatSession() {
    }

    // ==========================================
    // 1. ĐỒNG BỘ PHIÊN ĐĂNG NHẬP
    // ==========================================

    public static synchronized boolean syncSession(
            Context context
    ) {

        String token =
                SessionManager.getAccessToken(context);

        int userId =
                SessionManager.getCurrentUserId(context);

        if (userId <= 0 || token == null) {

            clearSession();

            return false;
        }

        if (sessionUserId != userId
                || !Objects.equals(sessionToken, token)) {

            messages.clear();

            generation++;

            sessionUserId = userId;

            sessionToken = token;
        }

        return true;
    }

    // ==========================================
    // 2. XÓA PHIÊN KHI ĐĂNG XUẤT
    // ==========================================

    public static synchronized void clearSession() {

        messages.clear();

        sessionToken = null;

        sessionUserId = 0;

        generation++;
    }

    // ==========================================
    // 3. TẠO CUỘC TRÒ CHUYỆN MỚI
    // ==========================================

    public static synchronized void newConversation() {

        messages.clear();

        generation++;
    }

    // ==========================================
    // 4. KIỂM TRA REQUEST CÒN HỢP LỆ
    // ==========================================

    public static synchronized long getGeneration() {

        return generation;
    }

    public static synchronized boolean isCurrent(
            Context context,
            long expectedGeneration
    ) {

        return syncSession(context)
                && generation == expectedGeneration;
    }

    // ==========================================
    // 5. THÊM TIN NHẮN
    // ==========================================

    public static synchronized void addUserMessage(
            String content
    ) {

        if (sessionUserId <= 0) {
            return;
        }

        messages.add(
                new AiModels.ChatItem(
                        "user",
                        content,
                        null
                )
        );

        trimMessages();
    }

    public static synchronized void addAssistantMessage(
            String content,
            List<AiModels.RecipeSuggestion> recipes
    ) {

        if (sessionUserId <= 0) {
            return;
        }

        messages.add(
                new AiModels.ChatItem(
                        "assistant",
                        content,
                        recipes
                )
        );

        trimMessages();
    }

    public static synchronized void removeLastUserMessage(
            String content
    ) {

        if (messages.isEmpty()) {
            return;
        }

        int lastIndex = messages.size() - 1;

        AiModels.ChatItem lastMessage =
                messages.get(lastIndex);

        if (lastMessage.isUser()
                && Objects.equals(
                lastMessage.content,
                content
        )) {

            messages.remove(lastIndex);
        }
    }

    public static synchronized void removePendingUserMessage() {

        if (messages.isEmpty()) {
            return;
        }

        int lastIndex = messages.size() - 1;

        if (messages.get(lastIndex).isUser()) {

            messages.remove(lastIndex);
        }
    }

    private static void trimMessages() {

        while (messages.size() > MAX_DISPLAY_MESSAGES) {

            messages.remove(0);
        }
    }

    // ==========================================
    // 6. LẤY TIN NHẮN HIỂN THỊ
    // ==========================================

    public static synchronized List<AiModels.ChatItem>
    getMessages() {

        return new ArrayList<>(messages);
    }

    // ==========================================
    // 7. LẤY LỊCH SỬ GỬI ĐẾN BACKEND
    // ==========================================

    public static synchronized List<AiModels.Message>
    getHistory() {

        List<AiModels.Message> history =
                new ArrayList<>();

        int start = Math.max(
                0,
                messages.size() - MAX_HISTORY_MESSAGES
        );

        for (int i = start; i < messages.size(); i++) {

            AiModels.ChatItem item = messages.get(i);

            if (item.content == null
                    || item.content.trim().isEmpty()) {

                continue;
            }

            String content = item.content;

            if (content.length() > 3000) {

                content = content.substring(0, 3000);
            }

            // Chỉ gửi nội dung văn bản.
            // Không gửi danh sách thẻ công thức.

            history.add(
                    new AiModels.Message(
                            item.role,
                            content
                    )
            );
        }

        return history;
    }
}
