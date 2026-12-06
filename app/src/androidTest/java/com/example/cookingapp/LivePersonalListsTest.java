package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(AndroidJUnit4.class)
public class LivePersonalListsTest extends LiveBackendTestSupport {
    private String token;
    private int mainId, dessertId, quickId;
    @Before public void owner() throws Exception {
        registerFixture();
        token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
    }
    private Result auth(String path, String method, JSONObject body, String bearer) throws Exception {
        return request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), path, method, body, bearer);
    }
    private JSONObject body(String title, String category, int minutes) throws Exception {
        return json("title", title, "category", category, "caption", "Mô tả thật " + title, "cover_image_url", "/uploads/fixture.png")
                .put("cooking_time", minutes).put("servings", 2)
                .put("ingredients", new JSONArray().put(new JSONObject().put("name", "Rice").put("amount", 1).put("unit", "cup")))
                .put("steps", new JSONArray().put(new JSONObject().put("step_number", 1).put("instruction", "Nấu món thật")));
    }
    private int seed(String title, String category, int minutes) throws Exception {
        Result created = auth("/api/recipes", "POST", body(title, category, minutes), token);
        assertEquals(201, created.status);
        int id = created.json.getInt("id");
        for (String action : new String[]{"save", "favorite"}) assertEquals(200, auth("/api/recipes/" + id + "/" + action, "POST", new JSONObject(), token).status);
        return id;
    }
    private void seedLists() throws Exception {
        mainId = seed("Cơm Nhà Thật", "MAIN", 20);
        dessertId = seed("Chè Nhà Thật", "DESSERT", 45);
        quickId = seed("Bánh Nhanh Thật", "DESSERT", 15);
        assertEquals(201, auth("/api/recipes/" + mainId + "/reviews", "POST", new JSONObject().put("rating", 5).put("content", "Đánh giá thật"), token).status);
    }
    private View card(Activity activity, int id) {
        LinearLayout list = activity.findViewById(R.id.recipeList);
        for (int i = 0; i < list.getChildCount(); i++) if (Integer.valueOf(id).equals(list.getChildAt(i).getTag())) return list.getChildAt(i);
        throw new AssertionError("Expected recipe card missing: " + id);
    }
    private void count(Activity activity, int expected) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> found.set(((LinearLayout)activity.findViewById(R.id.recipeList)).getChildCount() == expected
                    && !((TextView)activity.findViewById(R.id.recipeListStatus)).getText().toString().startsWith("Đang tải")));
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("List did not reach expected item count: " + expected);
    }
    private void text(Activity activity, int id, String expected) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> found.set(expected.contentEquals(((TextView)activity.findViewById(id)).getText())));
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("Expected real content was not displayed");
    }
    @Test public void favoritesFiltersSearchRecreationAndRemovalUseRealData() throws Exception {
        seedLists();
        try (ActivityScenario<Frame12FavoritesList> scenario = ActivityScenario.launch(Frame12FavoritesList.class)) {
            Frame12FavoritesList list = screen(Frame12FavoritesList.class);
            count(list, 3);
            main(() -> {
                assertEquals("Cơm Nhà Thật", ((TextView)card(list, mainId).findViewById(R.id.listRecipeTitle)).getText().toString());
                assertTrue(((TextView)card(list, mainId).findViewById(R.id.listRecipeRating)).getText().toString().contains("5"));
                list.findViewById(R.id.chipMain).performClick();
            });
            count(list, 1);
            Frame12FavoritesList rotated = rotateLandscape(Frame12FavoritesList.class);
            count(rotated, 1);
            main(() -> assertEquals("Cơm Nhà Thật", ((TextView)card(rotated, mainId).findViewById(R.id.listRecipeTitle)).getText().toString()));
            // Continue using the recreated Activity returned by the scenario.
            scenario.onActivity(a -> a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            long portraitDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
            while(screen(Frame12FavoritesList.class).getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_PORTRAIT && System.nanoTime()<portraitDeadline)Thread.sleep(50);
            Frame12FavoritesList portrait=screen(Frame12FavoritesList.class);
            main(() -> portrait.findViewById(R.id.chipDessert).performClick());
            count(portrait, 2);
            main(() -> portrait.findViewById(R.id.chipQuick).performClick());
            count(portrait, 2);
            main(() -> { portrait.findViewById(R.id.chipAll).performClick(); input(portrait, R.id.etSearchFavorite, "CHÈ"); });
            count(portrait, 1);
            scenario.recreate();
            Frame12FavoritesList restored = screen(Frame12FavoritesList.class);
            count(restored, 1);
            main(() -> {
                assertEquals("CHÈ", ((TextView)restored.findViewById(R.id.etSearchFavorite)).getText().toString());
                input(restored, R.id.etSearchFavorite, "Không tồn tại");
            });
            count(restored, 0);
            main(() -> input(restored, R.id.etSearchFavorite, ""));
            count(restored, 3);
            main(() -> card(restored, mainId).findViewById(R.id.listRecipeRemove).performClick());
            count(restored, 2);
            assertEquals(2, auth("/api/recipes/favorites/me", "GET", null, token).array.length());
            assertEquals(3, auth("/api/recipes/saved/me", "GET", null, token).array.length());
        }
        try (ActivityScenario<Frame12FavoritesList> reopened = ActivityScenario.launch(Frame12FavoritesList.class)) {
            count(screen(Frame12FavoritesList.class), 2);
        }
    }
    @Test public void savedRecipeOpensCorrectDetailAndUnsaveRefreshesList() throws Exception {
        seedLists();
        try (ActivityScenario<Frame14SavedList> scenario = ActivityScenario.launch(Frame14SavedList.class)) {
            Frame14SavedList list = screen(Frame14SavedList.class);
            count(list, 3);
            main(() -> card(list, mainId).performClick());
            CatalogRecipeDetailActivity detail = screen(CatalogRecipeDetailActivity.class);
            text(detail, R.id.recipeDetailTitle, "Cơm Nhà Thật");
            assertEquals(mainId, detail.getIntent().getIntExtra("CATALOG_RECIPE_ID", -1));
            text(detail, R.id.recipeDetailOverview, "Mô tả thật Cơm Nhà Thật");
            main(() -> {
                detail.findViewById(R.id.layoutInstructionHeader).performClick();
                assertTrue(((TextView)detail.findViewById(R.id.recipeIngredientText)).getText().toString().contains("Rice"));
            });
            ready(detail, R.id.btnSaveRecipe);
            main(() -> detail.findViewById(R.id.btnSaveRecipe).performClick());
            ready(detail, R.id.btnSaveRecipe);
            assertEquals(2, auth("/api/recipes/saved/me", "GET", null, token).array.length());
            main(() -> detail.findViewById(R.id.btnBack).performClick());
            assertSame(list, screen(Frame14SavedList.class));
            count(list, 2);
            assertEquals(3, auth("/api/recipes/favorites/me", "GET", null, token).array.length());
        }
        try (ActivityScenario<Frame14SavedList> reopened = ActivityScenario.launch(Frame14SavedList.class)) {
            count(screen(Frame14SavedList.class), 2);
        }
    }
    @Test public void emptyAndUnavailableSavedRecipesAreHandledWithoutPrivateContent() throws Exception {
        try (ActivityScenario<Frame14SavedList> scenario = ActivityScenario.launch(Frame14SavedList.class)) {
            Frame14SavedList list = screen(Frame14SavedList.class);
            count(list, 0);
            text(list, R.id.recipeListStatus, "Chưa có công thức đã lưu");
            main(() -> assertEquals(View.VISIBLE, list.findViewById(R.id.recipeListExplore).getVisibility()));
            int id = seed("Will Become Private", "MAIN", 15);
            // Viewing as a second account after the owner changes privacy.
            String readerEmail = "reader-" + email;
            assertEquals(201, api("/api/auth/register", json("username", username + "reader", "email", readerEmail, "password", FIXTURE_PASSWORD)).status);
            String reader = login(readerEmail, FIXTURE_PASSWORD).json.getString("access_token");
            auth("/api/recipes/" + id + "/save", "POST", new JSONObject(), reader);
            JSONObject privateBody = body("Will Become Private", "MAIN", 15).put("privacy", "ONLY_ME");
            assertEquals(200, auth("/api/recipes/" + id, "PUT", privateBody, token).status);
            SessionManager.saveAccessToken(context, reader);
            scenario.recreate();
            Frame14SavedList restored = screen(Frame14SavedList.class);
            count(restored, 1);
            main(() -> {
                View row = card(restored, id);
                assertEquals("Công thức không còn khả dụng", ((TextView)row.findViewById(R.id.listRecipeTitle)).getText().toString());
                assertFalse(row.isClickable());
                row.findViewById(R.id.listRecipeRemove).performClick();
            });
            count(restored, 0);
            assertEquals(0, auth("/api/recipes/saved/me", "GET", null, reader).array.length());
        }
    }
}
