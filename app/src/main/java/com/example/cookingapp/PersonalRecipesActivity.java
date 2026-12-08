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

public abstract class PersonalRecipesActivity extends androidx.appcompat.app.AppCompatActivity {
    protected abstract boolean savedList();
    private ApiService api;
    private LinearLayout container;
    private EditText search;
    private TextView status;
    private int filter = R.id.chipAll;
    private final List<ApiService.SearchRecipeItem> recipes = new ArrayList<>();
    private final Set<Integer> removing = new HashSet<>();
    private Call<List<ApiService.SearchRecipeItem>> loading;
    private int generation;
    private String accountToken;
    private boolean loaded;
    private boolean chooseForSchedule, pickerMode;
    private static final int EDIT_SCHEDULE = 320;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(savedList() ? R.layout.activity_saved_list : R.layout.activity_favorites_list);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { handleBack(); }
        });
        if (!SessionManager.requireAuthenticated(this)) return;
        accountToken = SessionManager.getAccessToken(this);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        container = findViewById(R.id.recipeList);
        status = findViewById(R.id.recipeListStatus);
        search = findViewById(savedList() ? R.id.etSearchSaved : R.id.etSearchFavorite);
        pickerMode = savedList() && getIntent().getBooleanExtra("CATALOG_PICK", false);
        chooseForSchedule = state != null && state.getBoolean("choose_for_schedule");
        if (state != null) filter = state.getInt("recipe_filter", R.id.chipAll);
        findViewById(R.id.btnBack).setOnClickListener(v -> handleBack());
        findViewById(R.id.recipeListRetry).setOnClickListener(v -> load());
        findViewById(R.id.recipeListExplore).setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        findViewById(savedList() ? R.id.btnBookmarkHeader : R.id.btnHeartHeader).setOnClickListener(v -> load());
        findViewById(savedList() ? R.id.btnScheduleCooking : R.id.btnExploreMore).setOnClickListener(v -> {
            if (!savedList()) startActivity(new Intent(this, SearchActivity.class));
            else if (pickerMode) finish();
            else startActivity(new Intent(this, CatalogScheduleActivity.class));
        });
        for (int id : new int[]{R.id.chipAll, R.id.chipVegetarian, R.id.chipAppetizer, R.id.chipMain, R.id.chipSoup, R.id.chipVegetable, R.id.chipStarch, R.id.chipDessert, R.id.chipBeverage}) {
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
        loading = savedList() ? api.getCatalogSavedRecipes() : api.getCatalogFavoriteRecipes();
        loading.enqueue(new Callback<List<ApiService.SearchRecipeItem>>() {
            @Override public void onResponse(Call<List<ApiService.SearchRecipeItem>> call, Response<List<ApiService.SearchRecipeItem>> response) {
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
            @Override public void onFailure(Call<List<ApiService.SearchRecipeItem>> call, Throwable error) {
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

            TextView subtitle = findViewById(R.id.tvSubtitle);

            if (subtitle != null) {
                subtitle.setText(
                        pickerMode || chooseForSchedule
                                ? "Chọn một món để lên lịch nấu"
                                : "Danh sách các món ăn đã lưu"
                );
            }
        }
        container.removeAllViews();
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        for (int id : new int[]{R.id.chipAll, R.id.chipVegetarian, R.id.chipAppetizer, R.id.chipMain, R.id.chipSoup, R.id.chipVegetable, R.id.chipStarch, R.id.chipDessert, R.id.chipBeverage}) {
            TextView chip = findViewById(id);
            chip.setSelected(id == filter);
            chip.setBackgroundResource(id == filter ? R.drawable.bg_button_green : R.drawable.bg_pill_white);
            chip.setTextColor(android.graphics.Color.parseColor(id == filter ? "#FFFFFF" : "#193B1C"));
        }
        if (!loaded) return;
        for (ApiService.SearchRecipeItem recipe : recipes) {
            if (!query.isEmpty() && (!recipe.available || !recipe.title.toLowerCase(Locale.ROOT).contains(query))) continue;
            if (filter == R.id.chipVegetarian && !"VEGETARIAN".equals(recipe.category)) continue;
            if (filter == R.id.chipAppetizer && !"APPETIZER".equals(recipe.category)) continue;
            if (filter == R.id.chipMain && !"MAIN".equals(recipe.category)) continue;
            if (filter == R.id.chipSoup && !"SOUP".equals(recipe.category)) continue;
            if (filter == R.id.chipVegetable && !"VEGETABLE".equals(recipe.category)) continue;
            if (filter == R.id.chipStarch && !"STARCH".equals(recipe.category)) continue;
            if (filter == R.id.chipDessert && !"DESSERT".equals(recipe.category)) continue;
            if (filter == R.id.chipBeverage && !"BEVERAGE".equals(recipe.category)) continue;
            addCard(recipe);
        }
        if (container.getChildCount() == 0) message(recipes.isEmpty()
                ? (savedList() ? "Chưa có công thức đã lưu" : "Chưa có công thức yêu thích")
                : "Không có công thức phù hợp", false, true);
        else message("", false, false);
        if (!savedList()) {
            UiText.set(((TextView)findViewById(R.id.tvSummaryTitle)), R.string.ui_1_s_cong_thuc_yeu_thich, recipes.size());
            int quick = 0;
            for (ApiService.SearchRecipeItem recipe : recipes) if (recipe.available && recipe.is_quick) quick++;
            UiText.set(((TextView)findViewById(R.id.tvSummaryDesc)), R.string.ui_1_s_mon_co_thoi_gian_nau_toi_da_30_phut, quick);
        }
    }
    private void addCard(ApiService.SearchRecipeItem recipe) {
        View card = getLayoutInflater().inflate(R.layout.item_personal_recipe, container, false);
        card.setTag(recipe.recipe_id);
        ((TextView)card.findViewById(R.id.listRecipeTitle)).setText(recipe.title);
        ((TextView)card.findViewById(R.id.listRecipeCategory)).setText(recipe.available ? recipe.category_name : "Không còn khả dụng");
        ((TextView)card.findViewById(R.id.listRecipeDetails)).setText(recipe.available ? details(recipe) : "");
        ((TextView)card.findViewById(R.id.listRecipeRating)).setText(recipe.available ? rating(recipe) : "—");
        ImageView image = card.findViewById(R.id.listRecipeImage);
        Glide.with(this).load(recipe.available ? ApiClient.resolveUrl(recipe.cover_image_url) : null)
                .placeholder(R.drawable.ic_bookmark).error(R.drawable.ic_bookmark).centerCrop().into(image);
        ImageButton remove = card.findViewById(R.id.listRecipeRemove);
        remove.setImageResource(savedList() ? R.drawable.ic_bookmark : R.drawable.ic_heart);
        remove.setContentDescription((savedList() ? "Bỏ lưu " : "Bỏ yêu thích ") + recipe.title);
        remove.setEnabled(!removing.contains(recipe.recipe_id));
        remove.setVisibility(pickerMode || chooseForSchedule ? View.GONE : View.VISIBLE);
        remove.setOnClickListener(v -> remove(recipe));
        card.setOnClickListener(recipe.available ? v -> openRecipe(recipe) : null);
        card.setClickable(recipe.available);
        card.setContentDescription(recipe.available ? "Mở công thức " + recipe.title : recipe.title);
        container.addView(card);
    }
    private void openRecipe(ApiService.SearchRecipeItem recipe) {
        if (pickerMode) {
            setResult(RESULT_OK,new Intent().putExtra("CATALOG_PICK_ID",recipe.recipe_id)); finish();
        } else startActivity(CatalogRecipeDetailActivity.createIntent(this,recipe.recipe_id));
    }

    private void remove(ApiService.SearchRecipeItem recipe) {
        if (!removing.add(recipe.recipe_id)) return;
        render();
        String token = accountToken;
        Call<ApiService.ToggleResponse> call = savedList() ? api.toggleCatalogSaved(recipe.recipe_id) : api.toggleCatalogFavorite(recipe.recipe_id);
        call.enqueue(new Callback<ApiService.ToggleResponse>() {
            @Override public void onResponse(Call<ApiService.ToggleResponse> ignored, Response<ApiService.ToggleResponse> response) {
                removing.remove(recipe.recipe_id);
                if (isFinishing() || isDestroyed() || !Objects.equals(token, SessionManager.getAccessToken(PersonalRecipesActivity.this))) return;
                if (response.isSuccessful() && response.body() != null && !response.body().active) recipes.remove(recipe);
                else if (!response.isSuccessful()) Toast.makeText(PersonalRecipesActivity.this, ApiErrorUtils.message(response, "Không thể cập nhật danh sách"), Toast.LENGTH_LONG).show();
                load();
            }
            @Override public void onFailure(Call<ApiService.ToggleResponse> ignored, Throwable error) {
                removing.remove(recipe.recipe_id);
                if (isFinishing() || isDestroyed() || !Objects.equals(token, SessionManager.getAccessToken(PersonalRecipesActivity.this))) return;
                Toast.makeText(PersonalRecipesActivity.this, "Chưa xác nhận được kết quả. Đang tải lại danh sách.", Toast.LENGTH_LONG).show();
                load();
            }
        });
    }
    static String rating(ApiService.RecipeResponse recipe) { return LegacyPersonalRecipesActivity.rating(recipe); }
    static String details(ApiService.RecipeResponse recipe) { return LegacyPersonalRecipesActivity.details(recipe); }
    static String category(String value) { return "MAIN".equals(value) ? "Món chính" : "DESSERT".equals(value) ? "Tráng miệng" : "Món khác"; }
    static String rating(ApiService.SearchRecipeItem recipe) { return recipe.average_rating == null ? "Chưa có đánh giá" : String.format(Locale.getDefault(), "%.1f (%d)", recipe.average_rating, recipe.review_count); }
    static String details(ApiService.SearchRecipeItem recipe) {
        return (recipe.cooking_time > 0 ? recipe.cooking_time + " phút • " : "")
                + (recipe.difficulty == null ? "" : recipe.difficulty)
                + (recipe.servings > 0 ? " • " + recipe.servings + " người" : "");
    }
}
