package com.example.cookingapp;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SearchRecipeAdapter
        extends RecyclerView.Adapter<SearchRecipeAdapter.RecipeViewHolder> {

    public interface RecipeActionListener {

        void onOpenRecipe(
                ApiService.SearchRecipeItem recipe
        );

        void onToggleSave(
                ApiService.SearchRecipeItem recipe
        );

        void onToggleFavorite(
                ApiService.SearchRecipeItem recipe
        );

        void onOpenRating(
                ApiService.SearchRecipeItem recipe
        );
    }

    private final List<ApiService.SearchRecipeItem> items =
            new ArrayList<>();

    private final boolean horizontal;

    private final RecipeActionListener listener;

    public SearchRecipeAdapter(
            boolean horizontal,
            RecipeActionListener listener
    ) {
        this.horizontal = horizontal;
        this.listener = listener;
    }

    public void setItems(
            List<ApiService.SearchRecipeItem> data,
            boolean append
    ) {
        if (!append) {
            items.clear();
        }

        if (data != null) {
            items.addAll(data);
        }

        notifyDataSetChanged();
    }

    public void refreshRecipe(
            int recipeId,
            boolean saved,
            boolean favorite,
            int favoriteCount
    ) {
        for (int i = 0; i < items.size(); i++) {

            ApiService.SearchRecipeItem item =
                    items.get(i);

            if (item.recipe_id == recipeId) {

                item.is_saved = saved;
                item.is_favorite = favorite;
                item.favorite_count = favoriteCount;

                notifyItemChanged(i);
            }
        }
    }

    private int dp(Context context, int value) {
        return Math.round(
                value * context.getResources()
                        .getDisplayMetrics().density
        );
    }

    @NonNull
    @Override
    public RecipeViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater
                .from(parent.getContext())
                .inflate(
                        R.layout.item_search_recipe,
                        parent,
                        false
                );

        RecyclerView.LayoutParams params =
                new RecyclerView.LayoutParams(
                        horizontal
                                ? dp(parent.getContext(), 270)
                                : ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        if (horizontal) {
            params.setMarginEnd(
                    dp(parent.getContext(), 12)
            );
        }

        params.bottomMargin =
                dp(parent.getContext(), 12);

        view.setLayoutParams(params);

        return new RecipeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecipeViewHolder holder,
            int position
    ) {
        ApiService.SearchRecipeItem recipe =
                items.get(position);

        holder.name.setText(recipe.title);

        holder.category.setText(
                recipe.category_name != null && !recipe.category_name.trim().isEmpty()
                        ? recipe.category_name : categoryLabel(recipe.category)
        );

        if (recipe.average_rating == null
                || recipe.review_count == 0) {

            holder.rating.setText(
                    "☆ Chưa có đánh giá"
            );

        } else {

            holder.rating.setText(
                    String.format(
                            Locale.getDefault(),
                            "★ %.1f (%d đánh giá)",
                            recipe.average_rating,
                            recipe.review_count
                    )
            );
        }

        String unit = "phút";

        String difficulty =
                recipe.difficulty == null
                        ? ""
                        : recipe.difficulty;

        holder.info.setText(
                recipe.cooking_time
                        + " "
                        + unit
                        + "  •  "
                        + difficulty
                        + "  •  "
                        + recipe.servings
                        + " người"
        );

        holder.favoriteCount.setText(
                String.valueOf(recipe.favorite_count)
        );

        holder.reviewCount.setText(
                recipe.average_rating == null || recipe.review_count == 0
                        ? "—"
                        : String.format(Locale.US, "%.1f", recipe.average_rating)
        );

        holder.saveIcon.setImageResource(
                recipe.is_saved
                        ? R.drawable.save_icon_filled
                        : R.drawable.save_icon
        );

        holder.favoriteIcon.setImageResource(
                recipe.is_favorite
                        ? R.drawable.heart_red
                        : R.drawable.heart
        );

        Glide.with(holder.itemView)
                .load(
                        ApiClient.resolveUrl(
                                recipe.cover_image_url
                        )
                )
                .centerCrop()
                .into(holder.cover);

        holder.itemView.setOnClickListener(
                v -> listener.onOpenRecipe(recipe)
        );

        holder.cover.setOnClickListener(
                v -> listener.onOpenRecipe(recipe)
        );

        holder.viewRecipe.setOnClickListener(
                v -> listener.onOpenRecipe(recipe)
        );

        holder.saveIcon.setOnClickListener(
                v -> listener.onToggleSave(recipe)
        );

        holder.favoriteButton.setOnClickListener(
                v -> listener.onToggleFavorite(recipe)
        );

        holder.ratingButton.setOnClickListener(
                v -> listener.onOpenRating(recipe)
        );
    }

    public static String categoryLabel(String category) {

        if (category == null) {
            return "Món khác";
        }

        switch (category.toUpperCase(Locale.ROOT)) {

            case "APPETIZER":
                return "Món khai vị";
            case "VEGETABLE":
            case "VEGETABLES":
                return "Món rau";
            case "STARCH":
                return "Món tinh bột";
            case "DRINK":
            case "BEVERAGE":
                return "Đồ uống";
            case "MAIN":
                return "Món chính";

            case "SAVORY":
                return "Món mặn";

            case "VEGETARIAN":
                return "Món chay";

            case "DESSERT":
                return "Món tráng miệng";

            case "BEAN":
                return "Đậu";

            case "SOUP":
                return "Món canh";

            case "SNACK":
                return "Ăn vặt";

            case "OTHER":
                return "Món khác";

            default:
                return category;
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class RecipeViewHolder
            extends RecyclerView.ViewHolder {

        ImageView cover;
        ImageView saveIcon;
        ImageView favoriteIcon;

        TextView name;
        TextView category;
        TextView rating;
        TextView info;

        TextView favoriteCount;
        TextView reviewCount;

        View favoriteButton;
        View ratingButton;
        View viewRecipe;

        RecipeViewHolder(@NonNull View itemView) {
            super(itemView);

            cover = itemView.findViewById(
                    R.id.imgSearchRecipeCover
            );

            saveIcon = itemView.findViewById(
                    R.id.btnSearchSave
            );

            favoriteIcon = itemView.findViewById(
                    R.id.imgSearchFavorite
            );

            name = itemView.findViewById(
                    R.id.tvSearchRecipeName
            );

            category = itemView.findViewById(
                    R.id.tvSearchRecipeCategory
            );

            rating = itemView.findViewById(
                    R.id.tvSearchRecipeRating
            );

            info = itemView.findViewById(
                    R.id.tvSearchRecipeInfo
            );

            favoriteCount = itemView.findViewById(
                    R.id.tvSearchFavoriteCount
            );

            reviewCount = itemView.findViewById(
                    R.id.tvSearchReviewCount
            );

            favoriteButton = itemView.findViewById(
                    R.id.btnSearchFavorite
            );

            ratingButton = itemView.findViewById(
                    R.id.btnSearchRating
            );

            viewRecipe = itemView.findViewById(
                    R.id.btnViewRecipe
            );
        }
    }
}
