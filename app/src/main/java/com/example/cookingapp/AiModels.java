
package com.example.cookingapp;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;

public final class AiModels {

    private AiModels() {
    }

    // ==========================================
    // 1. TIN NHẮN TRÒ CHUYỆN
    // ==========================================

    public static class Message {

        @SerializedName("role")
        public String role;

        @SerializedName("content")
        public String content;

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    // ==========================================
    // 2. REQUEST GỬI ĐẾN BACKEND
    // ==========================================

    public static class ChatRequest {

        @SerializedName("message")
        public String message;

        @SerializedName("history")
        public List<Message> history;

        public ChatRequest(
                String message,
                List<Message> history
        ) {
            this.message = message;
            this.history = history;
        }
    }

    // ==========================================
    // 3. CÔNG THỨC DO AI GỢI Ý
    // ==========================================

    public static class RecipeSuggestion {

        @SerializedName("source")
        public String source;

        @SerializedName("recipe_id")
        public int recipeId;

        @SerializedName("post_id")
        public Integer postId;

        @SerializedName("title")
        public String title;

        @SerializedName("cover_image_url")
        public String coverImageUrl;

        @SerializedName("cooking_time")
        public Integer cookingTime;

        @SerializedName("cooking_time_unit")
        public String cookingTimeUnit;

        @SerializedName("difficulty")
        public String difficulty;

        @SerializedName("privacy")
        public String privacy;

        @SerializedName("author_username")
        public String authorUsername;

        public boolean isCatalog() {
            return "CATALOG".equalsIgnoreCase(source);
        }

        public boolean isSocial() {
            return "SOCIAL".equalsIgnoreCase(source);
        }
    }

    // ==========================================
    // 4. RESPONSE NHẬN TỪ BACKEND
    // ==========================================

    public static class ChatResponse {

        @SerializedName("status")
        public String status;

        @SerializedName("reply")
        public String reply;

        @SerializedName("recipes")
        public List<RecipeSuggestion> recipes;
    }

    // ==========================================
    // 5. TIN NHẮN HIỂN THỊ TRÊN GIAO DIỆN
    // ==========================================

    public static class ChatItem {

        public final String role;

        public final String content;

        public final List<RecipeSuggestion> recipes;

        public ChatItem(
                String role,
                String content,
                List<RecipeSuggestion> recipes
        ) {
            this.role = role;
            this.content = content;

            this.recipes = recipes == null
                    ? new ArrayList<>()
                    : new ArrayList<>(recipes);
        }

        public boolean isUser() {
            return "user".equals(role);
        }
    }
}
