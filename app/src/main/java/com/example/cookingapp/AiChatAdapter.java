
package com.example.cookingapp;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import io.noties.markwon.Markwon;
public class AiChatAdapter
        extends RecyclerView.Adapter<AiChatAdapter.MessageViewHolder> {

    public interface OnRecipeClickListener {
        void onRecipeClick(AiModels.RecipeSuggestion recipe);
    }

    private final List<AiModels.ChatItem> messages =
            new ArrayList<>();

    private final OnRecipeClickListener recipeClickListener;
    private Markwon markwon;

    public AiChatAdapter(
            OnRecipeClickListener recipeClickListener
    ) {
        this.recipeClickListener = recipeClickListener;
    }

    public void submitMessages(
            List<AiModels.ChatItem> newMessages
    ) {
        messages.clear();

        if (newMessages != null) {
            messages.addAll(newMessages);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_ai_message,
                        parent,
                        false
                );

        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MessageViewHolder holder,
            int position
    ) {
        AiModels.ChatItem item = messages.get(position);

        Context context = holder.itemView.getContext();

        boolean isUser = item.isUser();

        if (isUser) {

            holder.messageText.setText(item.content);

        } else {

            if (markwon == null) {
                markwon = Markwon.create(context);
            }

            markwon.setMarkdown(
                    holder.messageText,
                    item.content == null ? "" : item.content
            );
        }

        // Xóa các thẻ cũ khi RecyclerView tái sử dụng View.
        holder.recipeContainer.removeAllViews();

        holder.recipeContainer.setVisibility(View.GONE);
        holder.recipeHeading.setVisibility(View.GONE);

        // ==========================================
        // 1. HIỂN THỊ TIN NHẮN
        // ==========================================

        if (isUser) {

            holder.messageRow.setGravity(
                    Gravity.END | Gravity.TOP
            );

            holder.avatar.setVisibility(View.GONE);

            holder.messageText.setBackgroundResource(
                    R.drawable.bg_ai_user_message
            );

        } else {

            holder.messageRow.setGravity(
                    Gravity.START | Gravity.TOP
            );

            holder.avatar.setVisibility(View.VISIBLE);

            holder.avatar.setImageResource(
                    R.drawable.face_panda
            );

            holder.avatar.setBackgroundResource(
                    R.drawable.bg_circle_white
            );

            holder.messageText.setBackgroundResource(
                    R.drawable.bg_card
            );
        }

        boolean hasRecipes =
                !isUser
                        && item.recipes != null
                        && !item.recipes.isEmpty();

        // Giới hạn chiều rộng của nội dung tin nhắn.
        holder.messageRow.post(() -> {

            if (holder.getBindingAdapterPosition()
                    != position) {
                return;
            }

            int availableWidth =
                    holder.messageRow.getWidth()
                            - holder.messageRow.getPaddingLeft()
                            - holder.messageRow.getPaddingRight();

            if (availableWidth <= 0) {
                return;
            }

            int maxWidth = isUser
                    ? (int) (availableWidth * 0.85f)
                    : availableWidth - dp(context, 44);

            maxWidth = Math.max(
                    dp(context, 80),
                    maxWidth
            );

            holder.messageText.setMaxWidth(maxWidth);

            LinearLayout.LayoutParams params =
                    (LinearLayout.LayoutParams)
                            holder.messageContent
                                    .getLayoutParams();

            params.width = hasRecipes
                    ? maxWidth
                    : ViewGroup.LayoutParams.WRAP_CONTENT;

            holder.messageContent.setLayoutParams(params);
        });

        // ==========================================
        // 2. HIỂN THỊ CÔNG THỨC ĐỀ XUẤT
        // ==========================================

        if (hasRecipes) {

            holder.recipeHeading.setVisibility(View.VISIBLE);

            holder.recipeContainer.setVisibility(
                    View.VISIBLE
            );

            for (AiModels.RecipeSuggestion recipe
                    : item.recipes) {

                if (recipe != null) {
                    addRecipeCard(
                            holder.recipeContainer,
                            recipe
                    );
                }
            }
        }
    }

    private void addRecipeCard(
            LinearLayout container,
            AiModels.RecipeSuggestion recipe
    ) {
        Context context = container.getContext();

        View card = LayoutInflater.from(context)
                .inflate(
                        R.layout.item_ai_recipe,
                        container,
                        false
                );

        ImageView cover =
                card.findViewById(R.id.imgAiRecipeCover);

        TextView title =
                card.findViewById(R.id.tvAiRecipeTitle);

        TextView meta =
                card.findViewById(R.id.tvAiRecipeMeta);

        TextView source =
                card.findViewById(R.id.tvAiRecipeSource);

        title.setText(
                recipe.title == null
                        ? "Công thức món ăn"
                        : recipe.title
        );

        // Thời gian nấu và độ khó.
        StringBuilder metadata = new StringBuilder();

        if (recipe.cookingTime != null
                && recipe.cookingTime > 0) {

            metadata.append(recipe.cookingTime);

            metadata.append(" ");

            metadata.append(
                    recipe.cookingTimeUnit == null
                            ? "phút"
                            : recipe.cookingTimeUnit
            );
        }

        if (recipe.difficulty != null
                && !recipe.difficulty.trim().isEmpty()) {

            if (metadata.length() > 0) {
                metadata.append(" · ");
            }

            metadata.append(recipe.difficulty);
        }

        meta.setText(metadata.toString());

        meta.setVisibility(
                metadata.length() > 0
                        ? View.VISIBLE
                        : View.GONE
        );

        // Phân biệt nguồn công thức.
        if (recipe.isCatalog()) {

            source.setText("Công thức hệ thống");

        } else if (recipe.isSocial()) {

            source.setText("Công thức cộng đồng");

        } else {

            source.setText("Công thức món ăn");
        }

        // Tải ảnh bìa bằng Glide.
        String imageUrl =
                ApiClient.resolveUrl(recipe.coverImageUrl);

        Glide.with(cover)
                .load(imageUrl)
                .placeholder(R.drawable.face_panda)
                .error(R.drawable.face_panda)
                .centerCrop()
                .into(cover);

        // Sự kiện mở chi tiết công thức.
        card.setOnClickListener(v -> {

            if (recipeClickListener != null) {

                recipeClickListener.onRecipeClick(recipe);
            }
        });

        container.addView(card);
    }

    private int dp(Context context, float value) {

        return Math.round(
                value * context.getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class MessageViewHolder
            extends RecyclerView.ViewHolder {

        LinearLayout messageRow;
        LinearLayout messageContent;
        LinearLayout recipeContainer;

        ImageView avatar;

        TextView messageText;
        TextView recipeHeading;

        public MessageViewHolder(
                @NonNull View itemView
        ) {
            super(itemView);

            messageRow = itemView.findViewById(
                    R.id.layoutAiMessageRow
            );

            messageContent = itemView.findViewById(
                    R.id.layoutAiMessageContent
            );

            recipeContainer = itemView.findViewById(
                    R.id.containerAiRecipes
            );

            avatar = itemView.findViewById(
                    R.id.imgAiMessageAvatar
            );

            messageText = itemView.findViewById(
                    R.id.tvAiMessageText
            );

            recipeHeading = itemView.findViewById(
                    R.id.tvAiRecipeHeading
            );
        }
    }
}

