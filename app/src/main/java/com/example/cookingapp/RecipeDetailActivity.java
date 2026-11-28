package com.example.cookingapp;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RecipeDetailActivity extends AppCompatActivity {
    public static final String RECIPE_ID = "RECIPE_ID";
    private int recipeId, generation;
    private ApiService api;
    private boolean loaded, savedKnown, saved, saving, onlyFive;
    private final List<ApiService.ReviewItem> reviews = new ArrayList<>();
    private final List<Call<?>> requests = new ArrayList<>();
    public static Intent createIntent(Context context, int id) {
        return new Intent(context, RecipeDetailActivity.class).putExtra(RECIPE_ID, id);
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_recipe_detail);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        if (!SessionManager.requireAuthenticated(this)) return;
        recipeId = getIntent().getIntExtra(RECIPE_ID, -1);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        findViewById(R.id.recipeDetailRetry).setOnClickListener(v -> load());
        findViewById(R.id.btnSaveRecipe).setOnClickListener(v -> toggleSaved());
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            if (loaded) new ShareBottomSheetDialogFragment(recipeId).show(getSupportFragmentManager(), "share-recipe");
        });
        findViewById(R.id.layoutInstructionHeader).setOnClickListener(v -> {
            View content = findViewById(R.id.layoutInstructionContent);
            boolean expand = content.getVisibility() != View.VISIBLE;
            content.setVisibility(expand ? View.VISIBLE : View.GONE);
            ((ImageView)findViewById(R.id.imgInstructionChevron)).setImageResource(expand ? R.drawable.chevron_up : R.drawable.chevron_down);
        });
        findViewById(R.id.recipeReviewFilter).setOnClickListener(v -> { onlyFive = !onlyFive; renderReviews(); });
        findViewById(R.id.btnWriteReview).setOnClickListener(v -> {
            if (loaded) startActivity(new Intent(this, ReviewActivity.class).putExtra(RECIPE_ID, recipeId));
        });
    }
    @Override protected void onResume() { super.onResume(); if (api != null) load(); }
    @Override protected void onDestroy() { generation++; for (Call<?> call : requests) call.cancel(); super.onDestroy(); }
    private void load() {
        if (!SessionManager.requireAuthenticated(this)) return;
        for (Call<?> call : requests) call.cancel();
        requests.clear();
        int request = ++generation;
        loaded = false; savedKnown = false; saving = false;
        setText(R.id.recipeDetailHeading, "Chi tiết công thức");
        for (int id : new int[]{R.id.recipeOverviewCard,R.id.recipeInstructionsCard,R.id.recipeReviewsCard}) findViewById(id).setVisibility(View.GONE);
        status(recipeId > 0 ? "Đang tải công thức..." : "Không xác định được công thức cần mở", false);
        enableSave();
        if (recipeId <= 0) return;
        fetch(api.getRecipe(recipeId), request, recipe -> {
            loaded = true;
            status("", false);
            for (int id : new int[]{R.id.recipeOverviewCard,R.id.recipeInstructionsCard,R.id.recipeReviewsCard}) findViewById(id).setVisibility(View.VISIBLE);
            setText(R.id.recipeDetailHeading, recipe.title);
            setText(R.id.recipeDetailTitle, recipe.title);
            setText(R.id.recipeDetailCategory, PersonalRecipesActivity.category(recipe.category));
            setText(R.id.recipeDetailRating, PersonalRecipesActivity.rating(recipe));
            setText(R.id.recipeDetailTime, recipe.cooking_time > 0 ? recipe.cooking_time + " phút" : "Chưa có thời gian nấu");
            setText(R.id.recipeDetailDifficulty, recipe.difficulty);
            setText(R.id.recipeDetailServings, recipe.servings > 0 ? recipe.servings + " người" : "Chưa có khẩu phần");
            setText(R.id.recipeIngredientServings, recipe.servings > 0 ? recipe.servings + " người" : "");
            setText(R.id.recipeDetailOverview, recipe.caption == null || recipe.caption.trim().isEmpty() ? "Chưa có mô tả" : recipe.caption);
            Glide.with(this).load(ApiClient.resolveUrl(recipe.cover_image_url)).placeholder(R.drawable.ic_bookmark).error(R.drawable.ic_bookmark).into((ImageView)findViewById(R.id.recipeDetailImage));
            StringBuilder ingredients = new StringBuilder();
            if (recipe.ingredients != null) for (ApiService.IngredientInput item : recipe.ingredients) {
                if (ingredients.length() > 0) ingredients.append("\n");
                ingredients.append("• ").append(item.name).append(" — ").append(String.format(Locale.getDefault(), "%s", item.amount == (long)item.amount ? Long.toString((long)item.amount) : Double.toString(item.amount))).append(" ").append(item.unit);
            }
            setText(R.id.recipeIngredientText, ingredients.length() == 0 ? "Chưa có nguyên liệu" : ingredients.toString());
            LinearLayout steps = findViewById(R.id.recipeSteps);
            steps.removeAllViews();
            if (recipe.steps != null) for (ApiService.StepInput step : recipe.steps) {
                View row = getLayoutInflater().inflate(R.layout.item_recipe_step, steps, false);
                UiText.set(((TextView)row.findViewById(R.id.recipeStepTitle)), R.string.ui_buoc_1_s, step.step_number);
                ((TextView)row.findViewById(R.id.recipeStepInstruction)).setText(step.instruction);
                boolean hasMedia = step.media_url != null && !step.media_url.trim().isEmpty();
                boolean video = "VIDEO".equals(step.media_type);
                row.findViewById(R.id.recipeStepImage).setVisibility(hasMedia && !video ? View.VISIBLE : View.GONE);
                row.findViewById(R.id.recipeStepVideo).setVisibility(hasMedia && video ? View.VISIBLE : View.GONE);
                if (hasMedia && !video) Glide.with(this).load(ApiClient.resolveUrl(step.media_url)).into((ImageView)row.findViewById(R.id.recipeStepImage));
                if (hasMedia && video) row.findViewById(R.id.recipeStepVideo).setOnClickListener(v -> {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ApiClient.resolveUrl(step.media_url)))); }
                    catch (android.content.ActivityNotFoundException error) { Toast.makeText(this, "Không tìm thấy ứng dụng mở video", Toast.LENGTH_SHORT).show(); }
                });
                steps.addView(row);
            }
            enableSave();
            fetch(api.getReviews(recipeId), request, result -> { reviews.clear(); reviews.addAll(result); renderReviews(); });
        });
        fetch(api.getSavedRecipes(), request, result -> {
            saved = false;
            for (ApiService.RecipeResponse item : result) if (item.id == recipeId) saved = true;
            savedKnown = true;
            enableSave();
        });
    }
    private interface Loaded<T> { void accept(T value); }
    private <T> void fetch(Call<T> call, int request, Loaded<T> success) {
        String token = SessionManager.getAccessToken(this);
        requests.add(call);
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> ignored, Response<T> response) {
                if (request != generation || isFinishing() || isDestroyed() || !java.util.Objects.equals(token, SessionManager.getAccessToken(RecipeDetailActivity.this))) return;
                if (response.isSuccessful() && response.body() != null) success.accept(response.body());
                else failure(ApiErrorUtils.message(response, "Không thể tải công thức"));
            }
            @Override public void onFailure(Call<T> ignored, Throwable error) {
                if (!call.isCanceled() && request == generation && !isFinishing() && !isDestroyed() && java.util.Objects.equals(token, SessionManager.getAccessToken(RecipeDetailActivity.this))) failure("Không thể kết nối máy chủ. Vui lòng thử lại.");
            }
        });
    }
    private void failure(String message) { status(message, true); }
    private void status(String message, boolean retry) {
        setText(R.id.recipeDetailStatus, message);
        findViewById(R.id.recipeDetailStatus).setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.recipeDetailRetry).setVisibility(retry ? View.VISIBLE : View.GONE);
    }
    private void setText(int id, String value) { ((TextView)findViewById(id)).setText(value == null ? "" : value); }
    private void enableSave() {
        View button = findViewById(R.id.btnSaveRecipe);
        button.setEnabled(loaded && savedKnown && !saving);
        button.setSelected(saved);
        button.setAlpha(saved ? 0.55f : 1f);
        button.setContentDescription(saved ? "Bỏ lưu công thức" : "Lưu công thức");
    }
    private void toggleSaved() {
        if (!loaded || !savedKnown || saving) return;
        String token = SessionManager.getAccessToken(this);
        int request = generation;
        saving = true; enableSave();
        api.toggleSaved(recipeId).enqueue(new Callback<ApiService.ToggleResponse>() {
            @Override public void onResponse(Call<ApiService.ToggleResponse> call, Response<ApiService.ToggleResponse> response) {
                if (isFinishing() || isDestroyed() || request != generation || !java.util.Objects.equals(token, SessionManager.getAccessToken(RecipeDetailActivity.this))) return;
                saving = false;
                if (response.isSuccessful() && response.body() != null) {
                    saved = response.body().active;
                    enableSave();
                    Toast.makeText(RecipeDetailActivity.this, saved ? "Đã lưu công thức" : "Đã bỏ lưu công thức", Toast.LENGTH_SHORT).show();
                } else failure(ApiErrorUtils.message(response, "Không thể lưu thay đổi"));
            }
            @Override public void onFailure(Call<ApiService.ToggleResponse> call, Throwable error) {
                if (isFinishing() || isDestroyed() || request != generation || !java.util.Objects.equals(token, SessionManager.getAccessToken(RecipeDetailActivity.this))) return;
                saving = false;
                load();
            }
        });
    }
    private void renderReviews() {
        setText(R.id.recipeReviewFilter, onlyFive ? "Xem tất cả đánh giá" : "Lọc theo 5 sao");
        setText(R.id.recipeReviewCount, reviews.size() + " đánh giá");
        int[] counts = new int[6];
        LinearLayout list = findViewById(R.id.recipeReviews);
        list.removeAllViews();
        for (ApiService.ReviewItem review : reviews) {
            if (review.rating >= 1 && review.rating <= 5) counts[review.rating]++;
            if (onlyFive && review.rating != 5) continue;
            View row = getLayoutInflater().inflate(R.layout.item_recipe_review, list, false);
            String author = review.username == null ? "Người dùng" : review.username;
            ((TextView)row.findViewById(R.id.recipeReviewInitial)).setText(author.isEmpty() ? "?" : author.substring(0, 1).toUpperCase(Locale.ROOT));
            ((TextView)row.findViewById(R.id.recipeReviewAuthor)).setText(author);
            ((TextView)row.findViewById(R.id.recipeReviewRating)).setText(java.text.NumberFormat.getIntegerInstance(getResources().getConfiguration().getLocales().get(0)).format(review.rating));
            ((TextView)row.findViewById(R.id.recipeReviewText)).setText(review.content == null ? "" : review.content);
            list.addView(row);
        }
        int[] ids = {0,R.id.recipeRatingCount1,R.id.recipeRatingCount2,R.id.recipeRatingCount3,R.id.recipeRatingCount4,R.id.recipeRatingCount5};
        for (int i = 1; i <= 5; i++) setText(ids[i], Integer.toString(counts[i]));
        if (list.getChildCount() == 0) { TextView empty = new TextView(this); empty.setText(R.string.ui_chua_co_danh_gia_phu_hop); list.addView(empty); }
    }
}
