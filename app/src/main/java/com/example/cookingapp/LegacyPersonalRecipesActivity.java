package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.bumptech.glide.Glide;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class LegacyPersonalRecipesActivity extends androidx.appcompat.app.AppCompatActivity {
    protected abstract boolean savedList();
    private ApiService api;
    private LinearLayout container;
    private EditText search;
    private TextView status;
    private int filter = R.id.chipAll;
    private final List<ApiService.RecipeResponse> recipes = new ArrayList<>();
    private final Set<Integer> removing = new HashSet<>();
    private Call<List<ApiService.RecipeResponse>> loading;
    private int generation;
    private String accountToken;
    private boolean loaded;
    private boolean chooseForSchedule, pickerMode;
    private static final int EDIT_SCHEDULE = 320;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(savedList() ? R.layout.activity_legacy_saved_list : R.layout.activity_legacy_favorites_list);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { handleBack(); }
        });
        if (!SessionManager.requireAuthenticated(this)) return;
        accountToken = SessionManager.getAccessToken(this);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        container = findViewById(R.id.recipeList);
        status = findViewById(R.id.recipeListStatus);
        search = findViewById(savedList() ? R.id.etSearchSaved : R.id.etSearchFavorite);
        pickerMode = savedList() && getIntent().getBooleanExtra("PICK_RECIPE", false);
        chooseForSchedule = state != null && state.getBoolean("choose_for_schedule");
        if (state != null) filter = state.getInt("recipe_filter", R.id.chipAll);
        findViewById(R.id.btnBack).setOnClickListener(v -> handleBack());
        findViewById(R.id.recipeListRetry).setOnClickListener(v -> load());
        findViewById(R.id.recipeListExplore).setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        findViewById(savedList() ? R.id.btnBookmarkHeader : R.id.btnHeartHeader).setOnClickListener(v -> load());
        findViewById(savedList() ? R.id.btnScheduleCooking : R.id.btnExploreMore).setOnClickListener(v -> {
            if (!savedList()) startActivity(new Intent(this, SearchActivity.class));
            else if (pickerMode) finish();
            else { chooseForSchedule = !chooseForSchedule; render(); }
        });
        for (int id : new int[]{R.id.chipAll, R.id.chipMain, R.id.chipQuick, R.id.chipDessert}) {
            findViewById(id).setOnClickListener(v -> { filter = id; render(); });
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }
    @Override protected void onResume() {
        super.onResume();
        if (api == null) return;
        if (!SessionManager.requireAuthenticated(this)) { recipes.clear(); container.removeAllViews(); return; }
        String latest = SessionManager.getAccessToken(this);
        if (!Objects.equals(accountToken, latest)) { recipes.clear(); removing.clear(); accountToken = latest; }
        load();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("recipe_filter", filter);
        state.putBoolean("choose_for_schedule", chooseForSchedule);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        generation++;
        if (loading != null) loading.cancel();
        super.onDestroy();
    }
    private void handleBack() {
        if (chooseForSchedule && !pickerMode) { chooseForSchedule = false; render(); }
        else finish();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != EDIT_SCHEDULE) return;
        chooseForSchedule = false; render();
        if (result == RESULT_OK && data != null) startActivity(Frame13CookingSchedule.createIntent(this, data.getStringExtra(ScheduleEditorActivity.DATE)));
    }
    private boolean current(int request, String token) {
        return !isFinishing() && !isDestroyed() && request == generation && Objects.equals(token, SessionManager.getAccessToken(this));
    }
    private void load() {
        if (loading != null) loading.cancel();
        int request = ++generation;
        String token = accountToken;
        loaded = false;
        container.removeAllViews();
        message("Đang tải danh sách...", false, false);
        if (!savedList()) {
            ((TextView)findViewById(R.id.tvSummaryTitle)).setText(R.string.ui_dang_tai_danh_sach);
            ((TextView)findViewById(R.id.tvSummaryDesc)).setText("");
        }
        loading = savedList() ? api.getSavedRecipes() : api.getFavoriteRecipes();
        loading.enqueue(new Callback<List<ApiService.RecipeResponse>>() {
            @Override public void onResponse(Call<List<ApiService.RecipeResponse>> call, Response<List<ApiService.RecipeResponse>> response) {
                if (!current(request, token)) return;
                if (!response.isSuccessful() || response.body() == null) {
                    message(ApiErrorUtils.message(response, "Không tải được danh sách"), true, false);
                    return;
                }
                recipes.clear();
                recipes.addAll(response.body());
                loaded = true;
                render();
            }
            @Override public void onFailure(Call<List<ApiService.RecipeResponse>> call, Throwable error) {
                if (current(request, token) && !call.isCanceled()) message("Không thể kết nối máy chủ. Vui lòng thử lại.", true, false);
            }
        });
    }
    private void message(String text, boolean retry, boolean explore) {
        status.setText(text);
        status.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.recipeListRetry).setVisibility(retry ? View.VISIBLE : View.GONE);
        findViewById(R.id.recipeListExplore).setVisibility(explore ? View.VISIBLE : View.GONE);
    }
    private void render() {
        if (container == null) return;
        if (savedList()) {
            ((TextView)findViewById(R.id.tvScheduleCooking)).setText(pickerMode ? "Hủy chọn món" : chooseForSchedule ? "Hủy lên lịch" : "Lên lịch nấu ăn");
            ((TextView)findViewById(R.id.tvSubtitle)).setText(pickerMode || chooseForSchedule ? "Chọn một món để lên lịch nấu" : "Danh sách các món ăn đã lưu");
        }
        container.removeAllViews();
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        for (int id : new int[]{R.id.chipAll, R.id.chipMain, R.id.chipQuick, R.id.chipDessert}) {
            TextView chip = findViewById(id);
            chip.setSelected(id == filter);
            chip.setBackgroundResource(id == filter ? R.drawable.bg_chip_selected : R.drawable.bg_chip_normal);
            chip.setTextColor(getColor(id == filter ? android.R.color.white : R.color.panda_green_dark));
        }
        if (!loaded) return;
        for (ApiService.RecipeResponse recipe : recipes) {
            if (!query.isEmpty() && (!recipe.available || !recipe.title.toLowerCase(Locale.ROOT).contains(query))) continue;
            if (filter == R.id.chipMain && !"MAIN".equals(recipe.category)) continue;
            if (filter == R.id.chipDessert && !"DESSERT".equals(recipe.category)) continue;
            if (filter == R.id.chipQuick && !recipe.is_quick) continue;
            addCard(recipe);
        }
        if (container.getChildCount() == 0) message(recipes.isEmpty()
                ? (savedList() ? "Chưa có công thức đã lưu" : "Chưa có công thức yêu thích")
                : "Không có công thức phù hợp", false, true);
        else message("", false, false);
        if (!savedList()) {
            UiText.set(((TextView)findViewById(R.id.tvSummaryTitle)), R.string.ui_1_s_cong_thuc_yeu_thich, recipes.size());
            int quick = 0;
            for (ApiService.RecipeResponse recipe : recipes) if (recipe.available && recipe.is_quick) quick++;
            UiText.set(((TextView)findViewById(R.id.tvSummaryDesc)), R.string.ui_1_s_mon_co_thoi_gian_nau_toi_da_30_phut, quick);
        }
    }
    private void addCard(ApiService.RecipeResponse recipe) {
        View card = getLayoutInflater().inflate(R.layout.item_personal_recipe, container, false);
        card.setTag(recipe.id);
        ((TextView)card.findViewById(R.id.listRecipeTitle)).setText(recipe.title);
        ((TextView)card.findViewById(R.id.listRecipeCategory)).setText(recipe.available ? category(recipe.category) : "Không còn khả dụng");
        ((TextView)card.findViewById(R.id.listRecipeDetails)).setText(recipe.available ? details(recipe) : "");
        ((TextView)card.findViewById(R.id.listRecipeRating)).setText(recipe.available ? rating(recipe) : "—");
        ImageView image = card.findViewById(R.id.listRecipeImage);
        Glide.with(this).load(recipe.available ? ApiClient.resolveUrl(recipe.cover_image_url) : null)
                .placeholder(R.drawable.ic_bookmark).error(R.drawable.ic_bookmark).centerCrop().into(image);
        ImageButton remove = card.findViewById(R.id.listRecipeRemove);
        remove.setImageResource(savedList() ? R.drawable.ic_bookmark : R.drawable.ic_heart);
        remove.setContentDescription((savedList() ? "Bỏ lưu " : "Bỏ yêu thích ") + recipe.title);
        remove.setEnabled(!removing.contains(recipe.id));
        remove.setVisibility(pickerMode || chooseForSchedule ? View.GONE : View.VISIBLE);
        remove.setOnClickListener(v -> remove(recipe));
        card.setOnClickListener(recipe.available ? v -> openRecipe(recipe) : null);
        card.setClickable(recipe.available);
        card.setContentDescription(recipe.available ? "Mở công thức " + recipe.title : recipe.title);
        container.addView(card);
    }
    private void openRecipe(ApiService.RecipeResponse recipe) {
        if (pickerMode) {
            setResult(RESULT_OK, new Intent().putExtra("CATALOG_RECIPE_ID", recipe.id).putExtra("RECIPE_TITLE", recipe.title));
            finish();
        } else if (chooseForSchedule) startActivityForResult(ScheduleEditorActivity.create(this, ScheduleDates.day(ScheduleDates.now()), null, recipe.id, recipe.title), EDIT_SCHEDULE);
        else startActivity(CatalogRecipeDetailActivity.createIntent(this, recipe.id));
    }
    private void remove(ApiService.RecipeResponse recipe) {
        if (!removing.add(recipe.id)) return;
        render();
        String token = accountToken;
        Call<ApiService.ToggleResponse> call = savedList() ? api.toggleSaved(recipe.id) : api.toggleFavorite(recipe.id);
        call.enqueue(new Callback<ApiService.ToggleResponse>() {
            @Override public void onResponse(Call<ApiService.ToggleResponse> ignored, Response<ApiService.ToggleResponse> response) {
                removing.remove(recipe.id);
                if (isFinishing() || isDestroyed() || !Objects.equals(token, SessionManager.getAccessToken(LegacyPersonalRecipesActivity.this))) return;
                if (response.isSuccessful() && response.body() != null && !response.body().active) recipes.remove(recipe);
                else if (!response.isSuccessful()) Toast.makeText(LegacyPersonalRecipesActivity.this, ApiErrorUtils.message(response, "Không thể cập nhật danh sách"), Toast.LENGTH_LONG).show();
                load();
            }
            @Override public void onFailure(Call<ApiService.ToggleResponse> ignored, Throwable error) {
                removing.remove(recipe.id);
                if (isFinishing() || isDestroyed() || !Objects.equals(token, SessionManager.getAccessToken(LegacyPersonalRecipesActivity.this))) return;
                Toast.makeText(LegacyPersonalRecipesActivity.this, "Chưa xác nhận được kết quả. Đang tải lại danh sách.", Toast.LENGTH_LONG).show();
                load();
            }
        });
    }
    static String category(String value) { return "MAIN".equals(value) ? "Món chính" : "DESSERT".equals(value) ? "Tráng miệng" : "Món khác"; }
    static String rating(ApiService.RecipeResponse recipe) { return recipe.average_rating == null ? "Chưa có đánh giá" : String.format(Locale.getDefault(), "%.1f (%d)", recipe.average_rating, recipe.review_count); }
    static String details(ApiService.RecipeResponse recipe) {
        return (recipe.cooking_time > 0 ? recipe.cooking_time + " phút • " : "")
                + (recipe.difficulty == null ? "" : recipe.difficulty)
                + (recipe.servings > 0 ? " • " + recipe.servings + " người" : "");
    }
}
