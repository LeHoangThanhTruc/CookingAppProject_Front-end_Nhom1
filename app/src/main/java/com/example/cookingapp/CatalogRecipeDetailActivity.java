package com.example.cookingapp;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.math.BigDecimal;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CatalogRecipeDetailActivity extends AppCompatActivity {
    private static final String RECIPE_ID = "CATALOG_RECIPE_ID";
    private ApiService api;
    private int recipeId;
    private CatalogRecipeDetailResponse recipe;
    private Call<CatalogRecipeDetailResponse> detailCall;
    private Call<ApiService.ToggleResponse> actionCall;
    private boolean busy;

    public static Intent createIntent(Context context, int id) {
        return new Intent(context, CatalogRecipeDetailActivity.class).putExtra(RECIPE_ID, id);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_catalog_recipe_detail);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        if (!SessionManager.requireAuthenticated(this)) return;
        recipeId = getIntent().getIntExtra(RECIPE_ID, -1);
        api = ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        findViewById(R.id.recipeDetailRetry).setOnClickListener(v -> load());
        findViewById(R.id.btnSaveRecipe).setOnClickListener(v -> toggle(true));
        findViewById(R.id.btnCatalogFavorite).setOnClickListener(v -> toggle(false));
        findViewById(R.id.layoutInstructionHeader).setOnClickListener(v -> {
            View content = findViewById(R.id.layoutInstructionContent);
            boolean expand = content.getVisibility() != View.VISIBLE;
            content.setVisibility(expand ? View.VISIBLE : View.GONE);
            ((ImageView)findViewById(R.id.imgInstructionChevron)).setImageResource(expand ? R.drawable.chevron_up : R.drawable.chevron_down);
        });
        findViewById(R.id.btnWriteReview).setOnClickListener(v -> startActivity(CatalogReviewActivity.intent(this,recipeId)));
        findViewById(R.id.recipeReviewFilter).setOnClickListener(v -> {
            android.widget.PopupMenu menu = new android.widget.PopupMenu(this,v);
            menu.getMenu().add(0,0,0,"Tất cả đánh giá");
            for(int n=5;n>=1;n--) menu.getMenu().add(0,n,6-n,n+" sao");
            menu.setOnMenuItemClickListener(item->{filter=item.getItemId(); loadReviews(true); return true;}); menu.show();
        });
        findViewById(R.id.recipeDetailRating).setOnClickListener(v -> scrollReviews());
    }
    @Override protected void onResume() { super.onResume(); if (api != null) load(); }

    private boolean alive() { return !isFinishing() && !isDestroyed(); }
    private void text(int id, String value) { ((TextView)findViewById(id)).setText(value == null ? "" : value); }
    private void status(String message, boolean retry) {
        text(R.id.recipeDetailStatus, message);
        findViewById(R.id.recipeDetailStatus).setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.recipeDetailRetry).setVisibility(retry ? View.VISIBLE : View.GONE);
    }
    private void cards(boolean show) {
        for (int id : new int[]{R.id.recipeOverviewCard,R.id.recipeInstructionsCard,R.id.recipeReviewsCard})
            findViewById(id).setVisibility(show ? View.VISIBLE : View.GONE);
    }
    private void load() {
        if (!alive() || busy || !SessionManager.requireAuthenticated(this)) return;
        if (detailCall != null) detailCall.cancel();
        recipe = null;
        cards(false);
        buttons();
        if (recipeId <= 0) { status("Công thức không hợp lệ", false); return; }
        status("Đang tải công thức...", false);
        detailCall = api.getCatalogRecipeDetail(recipeId);
        detailCall.enqueue(new Callback<CatalogRecipeDetailResponse>() {
            @Override public void onResponse(Call<CatalogRecipeDetailResponse> call, Response<CatalogRecipeDetailResponse> response) {
                if (!alive() || call.isCanceled() || call != detailCall) return;
                if (response.code() == 401) { SessionManager.redirectToLogin(CatalogRecipeDetailActivity.this); return; }
                if (!response.isSuccessful() || response.body() == null) {
                    status("Không tải được công thức (" + response.code() + ")", true); return;
                }
                recipe = response.body();
                render();
            }
            @Override public void onFailure(Call<CatalogRecipeDetailResponse> call, Throwable t) {
                if (alive() && !call.isCanceled() && call == detailCall) status("Không thể kết nối máy chủ", true);
            }
        });
    }
    private void render() {
        status("", false);
        cards(true);
        text(R.id.recipeDetailTitle, recipe.title);
        text(R.id.recipeDetailCategory, recipe.category_name);
        text(R.id.recipeDetailRating, recipe.average_rating == null ? "Chưa đánh giá" : String.format(Locale.US,"%.1f",recipe.average_rating));
        text(R.id.recipeDetailTime, recipe.cooking_time + " phút");
        text(R.id.recipeDetailDifficulty, recipe.difficulty);
        String servings = recipe.servings + (recipe.servings_to > recipe.servings ? "–" + recipe.servings_to : "") + " người";
        text(R.id.recipeDetailServings, servings);
        text(R.id.recipeIngredientServings, servings);
        text(R.id.recipeDetailOverview, recipe.description);
        CatalogMediaRenderer.bindCover(findViewById(R.id.recipeDetailImage), recipe.cover_image_url);
        StringBuilder ingredients = new StringBuilder();
        if (recipe.ingredients != null) for (CatalogRecipeDetailResponse.Ingredient item : recipe.ingredients) {
            if (item == null) continue;
            if (ingredients.length() > 0) ingredients.append("\n");
            ingredients.append("• ").append(item.name).append(" — ").append(BigDecimal.valueOf(item.amount).stripTrailingZeros().toPlainString()).append(" ").append(item.unit);
        }
        text(R.id.recipeIngredientText, ingredients.length() == 0 ? "Chưa có nguyên liệu" : ingredients.toString());
        CatalogMediaRenderer.render(findViewById(R.id.catalogIngredientMedia), recipe.ingredient_media);
        LinearLayout steps = findViewById(R.id.recipeSteps);
        CatalogMediaRenderer.clearContainer(steps);
        if (recipe.steps != null) for (CatalogRecipeDetailResponse.Step step : recipe.steps) {
            if (step == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundColor(0xFFF0F7F0);
            row.setPadding(dp(12),dp(12),dp(12),dp(12));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1,-2);
            params.topMargin = dp(12);
            steps.addView(row,params);
            TextView title = new TextView(this);
            title.setText("Bước " + step.step_number);
            title.setTextColor(0xFF193B1C);
            title.setTextSize(15);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(title);
            TextView instruction = new TextView(this);
            instruction.setText(step.instruction);
            instruction.setTextColor(0xFF2D3748);
            instruction.setTextSize(14);
            instruction.setPadding(0,dp(6),0,dp(8));
            row.addView(instruction);
            LinearLayout media = new LinearLayout(this);
            media.setOrientation(LinearLayout.VERTICAL);
            row.addView(media,new LinearLayout.LayoutParams(-1,-2));
            CatalogMediaRenderer.renderStep(media,step);
        }
        text(R.id.recipeReviewCount, recipe.review_count + " đánh giá");
        int[] counts = {0,R.id.recipeRatingCount1,R.id.recipeRatingCount2,R.id.recipeRatingCount3,R.id.recipeRatingCount4,R.id.recipeRatingCount5};
        int[] bars = {0,R.id.catalogRatingProgress1,R.id.catalogRatingProgress2,R.id.catalogRatingProgress3,R.id.catalogRatingProgress4,R.id.catalogRatingProgress5};
        for (int i=1;i<=5;i++) {
            Integer count = recipe.rating_distribution == null ? null : recipe.rating_distribution.get(String.valueOf(i));
            int n = count == null ? 0 : count;
            text(counts[i],String.valueOf(n));
            ((ProgressBar)findViewById(bars[i])).setProgress(recipe.review_count == 0 ? 0 : Math.round(100f*n/recipe.review_count));
        }
        loadReviews(true);
        if(getIntent().getBooleanExtra("OPEN_REVIEWS",false)){getIntent().removeExtra("OPEN_REVIEWS");scrollReviews();}
        findViewById(R.id.btnWriteReview).setVisibility(View.VISIBLE);
        buttons();
    }
    private int filter=0, reviewOffset=0;
    private Call<CatalogInteractions.Page> reviewCall;
    private void scrollReviews(){ View v=findViewById(R.id.recipeReviewsCard); v.post(()->v.requestRectangleOnScreen(new android.graphics.Rect(0,0,v.getWidth(),dp(80)),false)); }
    private void loadReviews(boolean reset){
        if(reviewCall!=null)reviewCall.cancel();
        LinearLayout list=findViewById(R.id.recipeReviews);
        if(reset){CatalogMediaRenderer.clearContainer(list);reviewOffset=0;}
        text(R.id.recipeReviewFilter,filter==0?"Tất cả đánh giá ▾":"Lọc theo "+filter+" sao ▾");
        TextView status=new TextView(this);status.setText("Đang tải đánh giá...");list.addView(status);
        reviewCall=api.catalogReviews(recipeId,20,reviewOffset,filter==0?null:filter,false);
        reviewCall.enqueue(new Callback<CatalogInteractions.Page>(){
            public void onResponse(Call<CatalogInteractions.Page> c,Response<CatalogInteractions.Page> r){
                if(!alive()||c.isCanceled()||c!=reviewCall)return;
                if(r.code()==401){SessionManager.redirectToLogin(CatalogRecipeDetailActivity.this);return;}
                if(!r.isSuccessful()||r.body()==null){status.setText("Không tải được đánh giá. Nhấn để thử lại");status.setOnClickListener(v->loadReviews(true));return;}
                list.removeView(status); CatalogInteractions.Page page=r.body();
                if(page.data!=null)for(CatalogInteractions.Item item:page.data){
                    LinearLayout row=new LinearLayout(CatalogRecipeDetailActivity.this);row.setOrientation(1);row.setPadding(0,dp(10),0,dp(10));list.addView(row);
                    TextView name=new TextView(CatalogRecipeDetailActivity.this);name.setTextColor(0xFF193B1C);name.setTypeface(null,android.graphics.Typeface.BOLD);
                    name.setText((item.author==null||item.author.username==null||item.author.username.trim().isEmpty()?"Người dùng":item.author.username)+"   ★ "+item.rating);row.addView(name);
                    if(item.content!=null&&!item.content.isEmpty()){TextView body=new TextView(CatalogRecipeDetailActivity.this);body.setText(item.content);body.setTextColor(0xFF4A704D);row.addView(body);}
                    LinearLayout media=new LinearLayout(CatalogRecipeDetailActivity.this);media.setOrientation(1);row.addView(media);CatalogMediaRenderer.render(media,item.media_list);reviewOffset++;
                }
                if(reviewOffset==0){status.setText("Chưa có đánh giá phù hợp");list.addView(status);}
                else if(reviewOffset<page.total){android.widget.Button more=new android.widget.Button(CatalogRecipeDetailActivity.this);more.setText("Xem thêm đánh giá");list.addView(more);more.setOnClickListener(v->{list.removeView(more);loadReviews(false);});}
            }
            public void onFailure(Call<CatalogInteractions.Page> c,Throwable t){if(alive()&&!c.isCanceled()&&c==reviewCall){status.setText("Không tải được đánh giá. Nhấn để thử lại");status.setOnClickListener(v->loadReviews(true));}}
        });
    }
    private void buttons() {
        ImageView save = findViewById(R.id.btnSaveRecipe);
        save.setEnabled(recipe != null && !busy);
        findViewById(R.id.btnCatalogFavorite).setEnabled(recipe != null && !busy);
        if (recipe == null) return;
        save.setColorFilter(recipe.is_saved ? 0xFF2D7A32 : 0xFF718096);
        save.setContentDescription(recipe.is_saved ? "Bỏ lưu công thức" : "Lưu công thức");
        text(R.id.btnCatalogFavorite,(recipe.is_favorite ? "♥ Đã yêu thích" : "♡ Yêu thích") + " (" + recipe.favorite_count + ")");
    }
    private void toggle(boolean save) {
        if (recipe == null || busy || !SessionManager.requireAuthenticated(this)) return;
        busy = true;
        buttons();
        actionCall = save ? api.toggleCatalogSaved(recipeId) : api.toggleCatalogFavorite(recipeId);
        actionCall.enqueue(new Callback<ApiService.ToggleResponse>() {
            @Override public void onResponse(Call<ApiService.ToggleResponse> call, Response<ApiService.ToggleResponse> response) {
                if (!alive() || call.isCanceled()) return;
                busy = false;
                if (response.code() == 401) { SessionManager.redirectToLogin(CatalogRecipeDetailActivity.this); return; }
                if (!response.isSuccessful() || response.body() == null) Toast.makeText(CatalogRecipeDetailActivity.this,"Không xác nhận được thay đổi",Toast.LENGTH_SHORT).show();
                load();
            }
            @Override public void onFailure(Call<ApiService.ToggleResponse> call, Throwable t) {
                if (!alive() || call.isCanceled()) return;
                busy = false;
                Toast.makeText(CatalogRecipeDetailActivity.this,"Chưa xác nhận được thay đổi",Toast.LENGTH_SHORT).show();
                load();
            }
        });
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    @Override protected void onDestroy() {
        if (reviewCall != null) reviewCall.cancel();
        if (detailCall != null) detailCall.cancel();
        if (actionCall != null) actionCall.cancel();
        super.onDestroy();
    }
}
