package com.example.cookingapp;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SearchActivity extends AppCompatActivity
        implements SearchRecipeAdapter.RecipeActionListener {

    private static final int PAGE_SIZE = 20;

    private static final int POPULAR_PAGE_SIZE = 10;

    private static final long SEARCH_DELAY = 400;

    private ApiService api;

    // ==================== VIEWS ====================

    private EditText edtSearchQuery;

    private Spinner spinnerMinRating;
    private Spinner spinnerDifficulty;
    private Spinner spinnerCookingTime;

    private LinearLayout layoutRecipeSearch;
    private LinearLayout layoutUserSearch;
    private LinearLayout layoutSearchCategories;

    private View cardAdvancedFilter;
    private View searchProgress;

    private ImageView imgChevron;

    private TextView tvSearchMode;
    private TextView tvSearchTitle;

    private TextView tvRecipeResultsTitle;
    private TextView tvRecipeResultCount;
    private TextView tvUserResultCount;

    private TextView tvEmptyRecipeResults;
    private TextView tvEmptyUserResults;

    private View btnMoreRecipeResults;
    private View btnMoreUsers;
    private View btnMorePopular;

    // ==================== ADAPTERS ====================

    private SearchUserAdapter userAdapter;

    private SearchRecipeAdapter recipeAdapter;

    private SearchRecipeAdapter popularAdapter;

    // ==================== SEARCH STATE ====================

    private boolean userMode = false;

    private boolean filterExpanded = true;

    private String selectedCategory = "ALL";


    private Double minRating = null;

    private String difficulty = null;

    private String timeFilter = null;

    private int searchGeneration = 0;

    private int popularGeneration = 0;

    private boolean popularLoading = false;

    private boolean popularExpanded = false;

    private boolean active = false;

    private int popularTotal = 0;

    private final List<ApiService.SearchCategoryItem>
            categories = new ArrayList<>();

    private final Set<Integer> pendingActions =
            new HashSet<>();

    private final List<Call<?>> actionCalls =
            new ArrayList<>();

    private Call<ApiService.SearchRecipeResponse>
            recipeCall;

    private Call<ApiService.SearchUserResponse>
            userCall;

    private Call<ApiService.SearchRecipeResponse>
            popularCall;

    private Call<ApiService.SearchCategoryResponse>
            categoryCall;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Runnable searchRunnable =
            () -> executeSearch(false);

    // ==================== LIFECYCLE ====================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_search);

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        api = ApiClient
                .getAuthenticatedClient(this)
                .create(ApiService.class);

        initViews();

        setupRecyclerViews();

        setupSpinners();

        setupEvents();

        renderCategories();
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (api == null || isFinishing()) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        active = true;

        if (!userMode) loadCategories();

        executeSearch(false);

        if (!userMode) {
            loadPopular(false);
        }
    }

    @Override
    protected void onPause() {

        active = false;

        handler.removeCallbacks(searchRunnable);

        cancelSearch();

        cancelPopular();

        if (categoryCall != null) {
            categoryCall.cancel();
            categoryCall = null;
        }

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacksAndMessages(null);

        cancelSearch();

        cancelPopular();

        if (categoryCall != null) {
            categoryCall.cancel();
        }

        for (Call<?> call : actionCalls) {
            call.cancel();
        }

        actionCalls.clear();

        super.onDestroy();
    }

    // ==================== INITIALIZATION ====================

    private void initViews() {

        edtSearchQuery = findViewById(
                R.id.edtSearchQuery
        );


        spinnerMinRating = findViewById(
                R.id.spinnerMinRating
        );

        spinnerDifficulty = findViewById(
                R.id.spinnerDifficulty
        );

        spinnerCookingTime = findViewById(
                R.id.spinnerCookingTime
        );

        layoutRecipeSearch = findViewById(
                R.id.layoutRecipeSearch
        );

        layoutUserSearch = findViewById(
                R.id.layoutUserSearch
        );

        layoutSearchCategories = findViewById(
                R.id.layoutSearchCategories
        );

        cardAdvancedFilter = findViewById(
                R.id.cardAdvancedFilter
        );

        searchProgress = findViewById(
                R.id.searchProgress
        );

        imgChevron = findViewById(
                R.id.imgChevron
        );

        tvSearchMode = findViewById(
                R.id.tvSearchMode
        );

        tvSearchTitle = findViewById(
                R.id.tvSearchTitle
        );

        tvRecipeResultsTitle = findViewById(
                R.id.tvRecipeResultsTitle
        );

        tvRecipeResultCount = findViewById(
                R.id.tvRecipeResultCount
        );

        tvUserResultCount = findViewById(
                R.id.tvUserResultCount
        );

        tvEmptyRecipeResults = findViewById(
                R.id.tvEmptyRecipeResults
        );

        tvEmptyUserResults = findViewById(
                R.id.tvEmptyUserResults
        );

        btnMoreRecipeResults = findViewById(
                R.id.btnMoreRecipeResults
        );

        btnMoreUsers = findViewById(
                R.id.btnMoreUsers
        );

        btnMorePopular = findViewById(
                R.id.btnMorePopular
        );
    }

    private void setupRecyclerViews() {

        RecyclerView rvRecipeResults =
                findViewById(R.id.rvRecipeResults);

        RecyclerView rvPopularRecipes =
                findViewById(R.id.rvPopularRecipes);

        RecyclerView rvUserResults =
                findViewById(R.id.rvUserResults);

        recipeAdapter =
                new SearchRecipeAdapter(true, this);

        popularAdapter =
                new SearchRecipeAdapter(false, this);

        userAdapter = new SearchUserAdapter();

        rvRecipeResults.setLayoutManager(
                new LinearLayoutManager(
                        this,
                        LinearLayoutManager.HORIZONTAL,
                        false
                )
        );

        rvPopularRecipes.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvUserResults.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvRecipeResults.setAdapter(recipeAdapter);

        rvPopularRecipes.setAdapter(popularAdapter);

        rvUserResults.setAdapter(userAdapter);
    }

    private void setupSpinners() {

        bindSpinner(
                spinnerMinRating,
                new String[]{
                        "Tất cả",
                        "Từ 3 sao",
                        "Từ 4 sao",
                        "Từ 4.5 sao",
                        "5 sao"
                }
        );

        bindSpinner(
                spinnerDifficulty,
                new String[]{
                        "Tất cả",
                        "Dễ",
                        "Trung bình",
                        "Khó"
                }
        );

        bindSpinner(
                spinnerCookingTime,
                new String[]{
                        "Tất cả",
                        "< 30 phút",
                        "< 60 phút",
                        "> 60 phút"
                }
        );
    }

    private void bindSpinner(
            Spinner spinner,
            String[] values
    ) {
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        values
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinner.setAdapter(adapter);
    }

    // ==================== EVENTS ====================

    private void setupEvents() {

        findViewById(R.id.btnHome)
                .setOnClickListener(v -> finish());

        findViewById(R.id.btnToggleFilter)
                .setOnClickListener(
                        this::showSearchModeMenu
                );

        findViewById(R.id.layoutAdvancedHeader)
                .setOnClickListener(
                        v -> toggleAdvancedFilter()
                );

        findViewById(R.id.btnApplyFilter)
                .setOnClickListener(
                        v -> applyFilters()
                );

        findViewById(R.id.btnResetFilter)
                .setOnClickListener(
                        v -> resetFilters()
                );

        btnMoreRecipeResults.setOnClickListener(
                v -> executeSearch(true)
        );

        btnMoreUsers.setOnClickListener(
                v -> executeSearch(true)
        );

        btnMorePopular.setOnClickListener(
                v -> {
                    if (popularLoading) return;
                    popularExpanded = !popularExpanded;
                    loadPopular(false);
                }
        );

        edtSearchQuery.addTextChangedListener(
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
                        scheduleSearch();
                    }

                    @Override
                    public void afterTextChanged(
                            Editable s
                    ) {
                    }
                }
        );

        edtSearchQuery.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId
                            == EditorInfo.IME_ACTION_SEARCH) {

                        executeSearch(false);

                        return true;
                    }

                    return false;
                }
        );
    }

    // ==================== SEARCH MODE ====================

    private void showSearchModeMenu(View anchor) {

        PopupMenu menu = new PopupMenu(this, anchor);

        menu.getMenu().add(
                0, 1, 0, "Tìm kiếm món ăn"
        );

        menu.getMenu().add(
                0, 2, 1, "Tìm kiếm người"
        );

        menu.setOnMenuItemClickListener(item -> {

            setSearchMode(item.getItemId() == 2);

            return true;
        });

        menu.show();
    }

    private void setSearchMode(boolean searchUsers) {

        if (userMode == searchUsers) {
            return;
        }

        cancelSearch();

        userMode = searchUsers;

        layoutUserSearch.setVisibility(
                userMode ? View.VISIBLE : View.GONE
        );

        layoutRecipeSearch.setVisibility(
                userMode ? View.GONE : View.VISIBLE
        );

        tvSearchMode.setText(
                userMode
                        ? "Tìm kiếm người"
                        : "Tìm kiếm món ăn"
        );

        tvSearchTitle.setText(
                userMode
                        ? "Người dùng"
                        : "Công thức nấu ăn"
        );

        edtSearchQuery.setHint(
                userMode
                        ? "Nhập tên tài khoản cần tìm"
                        : "Nhập tên món ăn cần tìm"
        );

        executeSearch(false);

        if (userMode) {
            cancelPopular();
        } else {
            loadCategories();
            loadPopular(false);
        }
    }

    // ==================== ADVANCED FILTER ====================

    private void toggleAdvancedFilter() {

        filterExpanded = !filterExpanded;

        cardAdvancedFilter.setVisibility(
                filterExpanded
                        ? View.VISIBLE
                        : View.GONE
        );

        imgChevron.setImageResource(
                filterExpanded
                        ? R.drawable.chevron_up
                        : R.drawable.chevron_down
        );
    }

    private void applyFilters() {

        Double[] ratings = {
                null, 3.0, 4.0, 4.5, 5.0
        };

        minRating = ratings[
                spinnerMinRating.getSelectedItemPosition()
                ];

        String[] difficulties = {
                null, "Dễ", "Trung bình", "Khó"
        };

        difficulty = difficulties[
                spinnerDifficulty.getSelectedItemPosition()
                ];

        String[] times = {
                null, "UNDER_30", "UNDER_60", "OVER_60"
        };

        timeFilter = times[
                spinnerCookingTime.getSelectedItemPosition()
                ];

        executeSearch(false);
    }

    private void resetFilters() {


        minRating = null;

        difficulty = null;

        timeFilter = null;

        selectedCategory = "ALL";


        spinnerMinRating.setSelection(0);

        spinnerDifficulty.setSelection(0);

        spinnerCookingTime.setSelection(0);

        renderCategories();

        executeSearch(false);
    }

    // ==================== CATEGORIES ====================

    private void loadCategories() {

        if (categoryCall != null) {
            categoryCall.cancel();
        }

        categoryCall = api.getCatalogCategories();

        categoryCall.enqueue(
                new Callback<ApiService.SearchCategoryResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.SearchCategoryResponse> call,
                            Response<ApiService.SearchCategoryResponse> response
                    ) {
                        if (!active
                                || call.isCanceled()
                                || call != categoryCall) {
                            return;
                        }

                        if (!checkResponse(response)) {
                            return;
                        }

                        categories.clear();

                        if (response.body().data != null) {
                            categories.addAll(
                                    response.body().data
                            );
                        }

                        renderCategories();
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.SearchCategoryResponse> call,
                            Throwable t
                    ) {
                        if (!call.isCanceled() && active) {
                            message("Không tải được thể loại món ăn");
                        }
                    }
                }
        );
    }

    private void renderCategories() {

        layoutSearchCategories.removeAllViews();

        addCategoryChip("ALL", "Tất cả");

        for (ApiService.SearchCategoryItem item : categories) {

            if (item.code == null
                    || "ALL".equalsIgnoreCase(item.code)
                    || "OTHER".equalsIgnoreCase(item.code)
                    || "Món khác".equalsIgnoreCase(item.name)) {
                continue;
            }

            addCategoryChip(
                    item.code,
                    item.name == null ? item.code : item.name
            );
        }
    }

    private void addCategoryChip(
            String code,
            String label
    ) {
        TextView chip = new TextView(this);

        boolean selected =
                code.equals(selectedCategory);

        chip.setText(label);

        chip.setTextSize(13);

        chip.setPadding(
                dp(16), dp(9), dp(16), dp(9)
        );

        chip.setTextColor(
                Color.parseColor(
                        selected
                                ? "#FFFFFF"
                                : "#193B1C"
                )
        );

        chip.setBackgroundResource(
                selected
                        ? R.drawable.bg_button_green
                        : R.drawable.bg_pill_white
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.setMarginEnd(dp(8));

        chip.setLayoutParams(params);

        chip.setOnClickListener(v -> {

            selectedCategory = code;

            renderCategories();

            executeSearch(false);
        });

        layoutSearchCategories.addView(chip);
    }

    // ==================== SEARCH CONTROL ====================

    private void scheduleSearch() {

        handler.removeCallbacks(searchRunnable);

        cancelSearch();

        clearSearchResults();

        handler.postDelayed(
                searchRunnable,
                SEARCH_DELAY
        );
    }

    private void cancelSearch() {

        searchGeneration++;

        if (recipeCall != null) {
            recipeCall.cancel();
            recipeCall = null;
        }

        if (userCall != null) {
            userCall.cancel();
            userCall = null;
        }

        if (searchProgress != null) {
            searchProgress.setVisibility(View.GONE);
        }
    }

    private void clearSearchResults() {

        recipeAdapter.setItems(null, false);

        userAdapter.setItems(null, false);

        tvRecipeResultCount.setText("");

        tvUserResultCount.setText("");

        btnMoreRecipeResults.setVisibility(View.GONE);

        btnMoreUsers.setVisibility(View.GONE);

        tvEmptyRecipeResults.setVisibility(View.GONE);

        tvEmptyUserResults.setVisibility(View.GONE);
    }

    private void executeSearch(boolean append) {

        if (!active || api == null) {
            return;
        }

        handler.removeCallbacks(searchRunnable);

        cancelSearch();

        if (!append) {
            clearSearchResults();
        }

        String query = edtSearchQuery
                .getText()
                .toString()
                .trim();

        int generation = searchGeneration;

        if (userMode) {

            searchUsers(
                    query,
                    append,
                    generation
            );

        } else {

            searchRecipes(
                    query,
                    append,
                    generation
            );
        }
    }

    // ==================== USER SEARCH API ====================

    private void searchUsers(
            String query,
            boolean append,
            int generation
    ) {
        if (query.isEmpty()) {

            tvEmptyUserResults.setText(
                    "Nhập tên tài khoản để tìm kiếm người dùng"
            );

            tvEmptyUserResults.setVisibility(View.VISIBLE);

            return;
        }

        int offset = append
                ? userAdapter.getItemCount()
                : 0;

        searchProgress.setVisibility(View.VISIBLE);

        btnMoreUsers.setEnabled(false);

        userCall = api.searchUsersV2(
                query,
                PAGE_SIZE,
                offset
        );

        userCall.enqueue(
                new Callback<ApiService.SearchUserResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.SearchUserResponse> call,
                            Response<ApiService.SearchUserResponse> response
                    ) {
                        if (!isCurrentSearch(generation)
                                || call.isCanceled()) {
                            return;
                        }

                        searchProgress.setVisibility(View.GONE);

                        btnMoreUsers.setEnabled(true);

                        if (!checkResponse(response)) {
                            return;
                        }

                        ApiService.SearchUserResponse body =
                                response.body();

                        userAdapter.setItems(
                                body.data,
                                append
                        );

                        tvUserResultCount.setText(
                                body.total + " kết quả"
                        );

                        tvEmptyUserResults.setText(
                                "Không tìm thấy người dùng"
                        );

                        tvEmptyUserResults.setVisibility(
                                body.total == 0
                                        ? View.VISIBLE
                                        : View.GONE
                        );

                        btnMoreUsers.setVisibility(
                                userAdapter.getItemCount()
                                        < body.total
                                        ? View.VISIBLE
                                        : View.GONE
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.SearchUserResponse> call,
                            Throwable t
                    ) {
                        if (!call.isCanceled()
                                && isCurrentSearch(generation)) {

                            searchProgress.setVisibility(View.GONE);

                            btnMoreUsers.setEnabled(true);

                            message("Không thể tìm kiếm người dùng");
                        }
                    }
                }
        );
    }

    // ==================== RECIPE SEARCH API ====================

    private void searchRecipes(
            String query,
            boolean append,
            int generation
    ) {
        tvRecipeResultsTitle.setText("Kết quả tìm kiếm");

        int offset = append
                ? recipeAdapter.getItemCount()
                : 0;

        searchProgress.setVisibility(View.VISIBLE);

        btnMoreRecipeResults.setEnabled(false);

        recipeCall = api.searchCatalogRecipes(
                query,
                selectedCategory,
                minRating,
                difficulty,
                timeFilter,
                PAGE_SIZE,
                offset
        );

        recipeCall.enqueue(
                new Callback<ApiService.SearchRecipeResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.SearchRecipeResponse> call,
                            Response<ApiService.SearchRecipeResponse> response
                    ) {
                        if (!isCurrentSearch(generation)
                                || call.isCanceled()) {
                            return;
                        }

                        searchProgress.setVisibility(View.GONE);

                        btnMoreRecipeResults.setEnabled(true);

                        if (!checkResponse(response)) {
                            return;
                        }

                        ApiService.SearchRecipeResponse body =
                                response.body();

                        recipeAdapter.setItems(
                                body.data,
                                append
                        );

                        tvRecipeResultCount.setText(
                                body.total + " kết quả"
                        );

                        tvEmptyRecipeResults.setVisibility(
                                body.total == 0
                                        ? View.VISIBLE
                                        : View.GONE
                        );

                        btnMoreRecipeResults.setVisibility(
                                recipeAdapter.getItemCount()
                                        < body.total
                                        ? View.VISIBLE
                                        : View.GONE
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.SearchRecipeResponse> call,
                            Throwable t
                    ) {
                        if (!call.isCanceled()
                                && isCurrentSearch(generation)) {

                            searchProgress.setVisibility(View.GONE);

                            btnMoreRecipeResults.setEnabled(true);

                            message("Không thể tìm kiếm công thức");
                        }
                    }
                }
        );
    }

    // ==================== POPULAR RECIPES ====================

    private void cancelPopular() {

        popularGeneration++;

        popularLoading = false;

        if (popularCall != null) {
            popularCall.cancel();
            popularCall = null;
        }
    }

    private void loadPopular(boolean append) {

        if (!active || userMode || api == null) {
            return;
        }

        if (append && popularLoading) {
            return;
        }

        if (append
                && popularAdapter.getItemCount()
                >= popularTotal) {

            message("Đã hiển thị tất cả công thức");

            return;
        }

        cancelPopular();

        int generation = popularGeneration;

        int offset = append
                ? popularAdapter.getItemCount()
                : 0;

        int limit = append
                ? POPULAR_PAGE_SIZE
                : (popularExpanded ? POPULAR_PAGE_SIZE : 1);

        if (!append) {
            popularAdapter.setItems(null, false);
        }

        popularLoading = true;

        btnMorePopular.setRotation(popularExpanded ? 90f : 0f);
        btnMorePopular.setEnabled(false);

        popularCall = api.getCatalogPopularRecipes(
                limit,
                offset
        );

        popularCall.enqueue(
                new Callback<ApiService.SearchRecipeResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.SearchRecipeResponse> call,
                            Response<ApiService.SearchRecipeResponse> response
                    ) {
                        if (!active
                                || userMode
                                || generation != popularGeneration
                                || call.isCanceled()) {
                            return;
                        }

                        popularLoading = false;

                        btnMorePopular.setEnabled(true);

                        if (!checkResponse(response)) {
                            return;
                        }

                        ApiService.SearchRecipeResponse body =
                                response.body();

                        popularTotal = body.total;

                        popularAdapter.setItems(
                                body.data,
                                append
                        );

                        btnMorePopular.setVisibility(
                                popularTotal > 1
                                        ? View.VISIBLE
                                        : View.GONE
                        );

                        btnMorePopular.setRotation(popularExpanded ? 90f : 0f);

                        if (popularExpanded
                                && body.data != null && !body.data.isEmpty()
                                && popularAdapter.getItemCount() < popularTotal) {
                            loadPopular(true);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.SearchRecipeResponse> call,
                            Throwable t
                    ) {
                        if (!call.isCanceled()
                                && active
                                && generation == popularGeneration) {

                            popularLoading = false;

                            btnMorePopular.setEnabled(true);

                            message("Không tải được công thức phổ biến");
                        }
                    }
                }
        );
    }

    // ==================== RECIPE ACTIONS ====================

    @Override
    public void onOpenRecipe(
            ApiService.SearchRecipeItem recipe
    ) {
        if (recipe == null
                || recipe.recipe_id <= 0
                || pendingActions.contains(recipe.recipe_id)) {
            return;
        }

        startActivity(
                CatalogRecipeDetailActivity.createIntent(
                        this,
                        recipe.recipe_id
                )
        );
    }

    @Override
    public void onOpenRating(ApiService.SearchRecipeItem recipe) {
        if (recipe == null || recipe.recipe_id <= 0 || pendingActions.contains(recipe.recipe_id)) return;
        startActivity(CatalogRecipeDetailActivity.createIntent(this, recipe.recipe_id).putExtra("OPEN_REVIEWS", true));
    }

    @Override
    public void onToggleSave(
            ApiService.SearchRecipeItem recipe
    ) {
        performRecipeAction(recipe, true);
    }

    @Override
    public void onToggleFavorite(
            ApiService.SearchRecipeItem recipe
    ) {
        performRecipeAction(recipe, false);
    }

    private void performRecipeAction(
            ApiService.SearchRecipeItem recipe,
            boolean saveAction
    ) {
        if (!active
                || recipe.recipe_id <= 0
                || pendingActions.contains(recipe.recipe_id)) {
            return;
        }

        if (!SessionManager.requireAuthenticated(this)) {
            return;
        }

        pendingActions.add(recipe.recipe_id);

        Call<ApiService.ToggleResponse> action =
                saveAction
                        ? api.toggleCatalogSaved(recipe.recipe_id)
                        : api.toggleCatalogFavorite(recipe.recipe_id);

        actionCalls.add(action);

        action.enqueue(
                new Callback<ApiService.ToggleResponse>() {

                    @Override
                    public void onResponse(
                            Call<ApiService.ToggleResponse> call,
                            Response<ApiService.ToggleResponse> response
                    ) {
                        pendingActions.remove(
                                recipe.recipe_id
                        );

                        actionCalls.remove(call);

                        if (!active || call.isCanceled()) {
                            return;
                        }

                        if (!checkResponse(response)) {
                            return;
                        }

                        // Đọc lại trạng thái thực tế từ server.

                        executeSearch(false);

                        if (!userMode) {
                            loadPopular(false);
                        }

                        message("Đã cập nhật công thức");
                    }

                    @Override
                    public void onFailure(
                            Call<ApiService.ToggleResponse> call,
                            Throwable t
                    ) {
                        pendingActions.remove(
                                recipe.recipe_id
                        );

                        actionCalls.remove(call);

                        if (!call.isCanceled() && active) {

                            message(
                                    "Chưa xác nhận được kết quả cập nhật"
                            );

                            executeSearch(false);

                            if (!userMode) {
                                loadPopular(false);
                            }
                        }
                    }
                }
        );
    }

    // ==================== HELPERS ====================

    private boolean isCurrentSearch(int generation) {

        return active
                && !isFinishing()
                && !isDestroyed()
                && generation == searchGeneration;
    }

    private boolean checkResponse(Response<?> response) {

        if (response.code() == 401) {

            SessionManager.redirectToLogin(this);

            return false;
        }

        if (!response.isSuccessful()
                || response.body() == null) {

            message(
                    "Không thể xử lý yêu cầu ("
                            + response.code()
                            + ")"
            );

            return false;
        }

        return true;
    }

    private int dp(int value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    private void message(String text) {

        Toast.makeText(
                this,
                text,
                Toast.LENGTH_SHORT
        ).show();
    }
}
