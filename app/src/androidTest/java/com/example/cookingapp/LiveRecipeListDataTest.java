package com.example.cookingapp;

import static org.junit.Assert.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class LiveRecipeListDataTest extends LiveBackendTestSupport {
    private String token;
    private ApiService service;
    @Before public void owner() throws Exception {
        registerFixture();
        token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
        service = ApiClient.getAuthenticatedClient(context).create(ApiService.class);
    }
    private JSONObject recipe(String category, String title, int minutes) throws Exception {
        return json("title", title, "category", category, "privacy", "PUBLIC", "cover_image_url", "/uploads/fixture.png")
                .put("cooking_time", minutes)
                .put("ingredients", new JSONArray().put(new JSONObject().put("name", "Rice").put("amount", 1).put("unit", "cup")))
                .put("steps", new JSONArray().put(new JSONObject().put("step_number", 1).put("instruction", "Cook")));
    }
    @Test public void androidClientDecodesRealRatingsAndFilters() throws Exception {
        JSONObject body = recipe("MAIN", "Cơm Nhà", 20);
        Result created = apiAuthed("/api/recipes", "POST", body, token);
        assertEquals(201, created.status);
        int id = created.json.getInt("id");
        ApiService.RecipeResponse unrated = service.getRecipe(id).execute().body();
        assertNotNull(unrated);
        assertNull(unrated.average_rating);
        assertEquals(0, unrated.review_count);
        assertTrue(service.toggleSaved(id).execute().isSuccessful());
        assertTrue(service.toggleFavorite(id).execute().isSuccessful());
        assertEquals(201, apiAuthed("/api/recipes/" + id + "/reviews", "POST", new JSONObject().put("rating", 5), token).status);
        List<ApiService.RecipeResponse> result = service.getSavedRecipes("Cơm", "MAIN", true).execute().body();
        assertNotNull(result);
        assertEquals(1, result.size());
        ApiService.RecipeResponse item = result.get(0);
        assertEquals(id, item.id);
        assertEquals("MAIN", item.category);
        assertEquals(5.0, item.average_rating, 0.001);
        assertEquals(1, item.review_count);
        assertTrue(item.available);
        assertTrue(item.is_quick);
        assertTrue(service.getFavoriteRecipes(null, "DESSERT", false).execute().body().isEmpty());
    }
    private Result apiAuthed(String path, String method, JSONObject body, String bearer) throws Exception {
        return request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), path, method, body, bearer);
    }
    @Test public void unavailableSavedRecipeDoesNotExposePrivateContent() throws Exception {
        JSONObject body = recipe("DESSERT", "Private Dessert", 45);
        int id = apiAuthed("/api/recipes", "POST", body, token).json.getInt("id");
        String readerEmail = "reader-" + email;
        assertEquals(201, api("/api/auth/register", json("username", username + "reader", "email", readerEmail, "password", FIXTURE_PASSWORD)).status);
        String reader = login(readerEmail, FIXTURE_PASSWORD).json.getString("access_token");
        assertEquals(200, apiAuthed("/api/recipes/" + id + "/save", "POST", new JSONObject(), reader).status);
        body.put("privacy", "ONLY_ME");
        assertEquals(200, apiAuthed("/api/recipes/" + id, "PUT", body, token).status);
        SessionManager.saveAccessToken(context, reader);
        List<ApiService.RecipeResponse> saved = service.getSavedRecipes().execute().body();
        assertNotNull(saved);
        assertEquals(1, saved.size());
        ApiService.RecipeResponse item = saved.get(0);
        assertFalse(item.available);
        assertNull(item.cover_image_url);
        assertNull(item.ingredients);
        assertNull(item.category);
        assertEquals("Công thức không còn khả dụng", item.title);
        assertEquals(403, service.getRecipe(id).execute().code());
        assertTrue(service.toggleSaved(id).execute().isSuccessful());
        assertTrue(service.getSavedRecipes().execute().body().isEmpty());
    }
}
