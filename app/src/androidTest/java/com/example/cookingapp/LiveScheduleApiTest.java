package com.example.cookingapp;

import static org.junit.Assert.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveScheduleApiTest extends LiveBackendTestSupport {
    @Test public void realScheduleApiCreatesEditsConfirmsOverlapAndDeletes() throws Exception {
        registerFixture();
        SessionManager.saveAccessToken(context, login(email, FIXTURE_PASSWORD).json.getString("access_token"));
        ApiService api = ApiClient.getAuthenticatedClient(context).create(ApiService.class);
        JSONObject body = json("title", "Scheduled Real Meal", "cover_image_url", "/uploads/fixture.png")
                .put("ingredients", new JSONArray().put(new JSONObject().put("name", "Rice").put("amount", 1).put("unit", "cup")))
                .put("steps", new JSONArray().put(new JSONObject().put("step_number", 1).put("instruction", "Cook")));
        Result created = request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/recipes", "POST", body, SessionManager.getAccessToken(context));
        assertEquals(201, created.status);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        long start = System.currentTimeMillis() + 3L * 86400000L;
        ApiService.ScheduleRequest data = new ApiService.ScheduleRequest(created.json.getInt("id"),
                format.format(new Date(start)), format.format(new Date(start + 3600000L)), "LUNCH", "Real schedule");
        retrofit2.Response<ApiService.ScheduleItem> response = api.createSchedule(data).execute();
        assertEquals(201, response.code());
        ApiService.ScheduleItem item = response.body();
        assertNotNull(item);
        assertEquals("Scheduled Real Meal", item.title);
        assertEquals("LUNCH", item.meal);
        assertNotNull(item.ends_at);
        assertTrue(item.available);
        assertFalse(item.needs_time_update);
        assertEquals(item.id, api.getSchedule(item.id).execute().body().id);
        assertEquals(1, api.getSchedules().execute().body().size());
        assertEquals(409, api.createSchedule(data).execute().code());
        assertEquals(1, api.getSchedules().execute().body().size());
        data.allow_overlap = true;
        ApiService.ScheduleItem overlap = api.createSchedule(data).execute().body();
        assertNotNull(overlap);
        ApiService.ScheduleRequest change = new ApiService.ScheduleRequest(item.recipe_id,
                format.format(new Date(start + 7200000L)), format.format(new Date(start + 10800000L)), "DINNER", "Edited");
        ApiService.ScheduleItem updated = api.updateSchedule(item.id, change).execute().body();
        assertNotNull(updated);
        assertEquals("DINNER", updated.meal);
        assertEquals("Edited", updated.note);
        assertEquals(204, api.deleteSchedule(item.id).execute().code());
        assertEquals(204, api.deleteSchedule(overlap.id).execute().code());
        assertTrue(api.getSchedules().execute().body().isEmpty());
    }
}
