package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.util.TreeIterables;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveProfileSettingsTest extends LiveBackendTestSupport {
    private String token;
    @Before public void createOwner() throws Exception {
        registerFixture();
        token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
    }
    private Result authed(String path, String method, JSONObject body, String bearer) throws Exception {
        return request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), path, method, body, bearer);
    }
    private void waitText(Activity activity, int id, String expected) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> found.set(expected.contentEquals(((TextView)activity.findViewById(id)).getText())));
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("Expected screen data did not refresh (view " + id + ")");
    }
    private void click(Activity activity, int id) throws Exception { ready(activity, id); main(() -> activity.findViewById(id).performClick()); }
    private void clickText(Activity activity, String text) throws Exception {
        AtomicBoolean clicked = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < end) {
            main(() -> {
                for (View view : TreeIterables.breadthFirstViewTraversal(activity.getWindow().getDecorView()))
                    if (view instanceof TextView && text.contentEquals(((TextView)view).getText())) {
                        view.performClick(); clicked.set(true); break;
                    }
            });
            if (clicked.get()) return;
            Thread.sleep(50);
        }
        fail("Expected navigation control did not appear");
    }
    private void absent(Activity activity, String... names) {
        for (String name : names) {
            int id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
            assertTrue(name + " remains on the screen", id == 0 || activity.findViewById(id) == null);
        }
    }
    private JSONObject other(String suffix) throws Exception {
        String account = username + suffix;
        String fullName = "Other " + suffix + " " + username;
        Result registered = api("/api/auth/register", json("username", account, "email", account + "@example.com",
                "full_name", fullName, "password", FIXTURE_PASSWORD));
        assertEquals(201, registered.status);
        Result signedIn = login(account, FIXTURE_PASSWORD);
        assertEquals(200, signedIn.status);
        return new JSONObject().put("id", signedIn.json.getJSONObject("user").getInt("id"))
                .put("username", account).put("email", account + "@example.com").put("name", fullName).put("token", signedIn.json.getString("access_token"));
    }
    private void uploadAvatar() throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.rgb(220, 32, 64));
        java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, png);
        bitmap.recycle();
        okhttp3.RequestBody image = okhttp3.RequestBody.create(okhttp3.MediaType.parse("image/png"), png.toByteArray());
        okhttp3.MultipartBody multipart = new okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("file", "fixture.png", image).build();
        okhttp3.Request upload = new okhttp3.Request.Builder().url(BuildConfig.API_BASE_URL + "api/profile/me/avatar")
                .header("Authorization", "Bearer " + token).post(multipart).build();
        try (okhttp3.Response response = new okhttp3.OkHttpClient().newCall(upload).execute()) {
            assertEquals(200, response.code());
            assertTrue(new JSONObject(response.body().string()).getString("avatar_url").startsWith("/uploads/"));
        }
    }
    private void waitAvatar(Activity activity, int id) throws Exception {
        AtomicBoolean loaded = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> {
                android.graphics.drawable.Drawable drawable = ((ImageView)activity.findViewById(id)).getDrawable();
                if (drawable instanceof BitmapDrawable) {
                    Bitmap bitmap = ((BitmapDrawable)drawable).getBitmap();
                    int color = bitmap.getPixel(bitmap.getWidth()/2, bitmap.getHeight()/2);
                    loaded.set(Color.red(color) > 150 && Color.green(color) < 80);
                }
            });
            if (loaded.get()) return;
            Thread.sleep(50);
        }
        fail("Avatar from real backend was not displayed");
    }

    @Test public void profileEditsPersistAndAvatarLoadsOnRecreationAndRelaunch() throws Exception {
        uploadAvatar();
        assertEquals(200, authed("/api/profile/me", "PATCH", json("bio", "Initial bio"), token).status);
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            Frame25MyProfileActivity profile = screen(Frame25MyProfileActivity.class);
            waitText(profile, R.id.tvProfileUsername, "@" + username);
            waitText(profile, R.id.tvProfileBio, "Initial bio");
            waitAvatar(profile, R.id.ivProfileAvatar);
            click(profile, R.id.menu_bio);
            Frame26BioActivity editor = screen(Frame26BioActivity.class);
            ready(editor, R.id.btnSubmit);
            main(() -> {
                assertFalse(editor.findViewById(R.id.edtEmail).isEnabled());
                input(editor, R.id.edtFullname, "");
                editor.findViewById(R.id.btnSubmit).performClick();
                assertNotNull(((TextView)editor.findViewById(R.id.edtFullname)).getError());
                input(editor, R.id.edtFullname, "Saved Profile Name");
                input(editor, R.id.edtPhone, "invalid");
                editor.findViewById(R.id.btnSubmit).performClick();
                assertNotNull(((TextView)editor.findViewById(R.id.edtPhone)).getError());
                input(editor, R.id.edtPhone, "08" + phone.substring(2));
                input(editor, R.id.edtBio, "Saved profile introduction");
                editor.findViewById(R.id.btnSubmit).performClick();
            });
            profile = screen(Frame25MyProfileActivity.class);
            waitText(profile, R.id.tvProfileFullName, "Saved Profile Name");
            waitText(profile, R.id.tvProfileBio, "Saved profile introduction");
            JSONObject persisted = authed("/api/profile/me", "GET", null, token).json;
            assertEquals("Saved Profile Name", persisted.getString("full_name"));
            assertEquals("08" + phone.substring(2), persisted.getString("phone_number"));
            scenario.recreate();
            waitText(screen(Frame25MyProfileActivity.class), R.id.tvProfileFullName, "Saved Profile Name");
        }
        try (ActivityScenario<Frame25MyProfileActivity> reopened = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            Frame25MyProfileActivity profile = screen(Frame25MyProfileActivity.class);
            waitText(profile, R.id.tvProfileFullName, "Saved Profile Name");
            waitText(profile, R.id.tvProfileBio, "Saved profile introduction");
            waitAvatar(profile, R.id.ivProfileAvatar);
        }
    }

    @Test public void friendNavigationUsesRealIdAndHidesPrivatePostsAndOwnerActions() throws Exception {
        JSONObject friend = other("friend");
        int friendId = friend.getInt("id");
        Result invitation = authed("/api/social/friend-requests", "POST", new JSONObject().put("friend_id", friendId), token);
        assertEquals(201, invitation.status);
        assertEquals(200, authed("/api/social/friend-requests/" + invitation.json.getInt("id") + "/accept", "POST", new JSONObject(), friend.getString("token")).status);
        for (String privacy : new String[]{"PUBLIC", "FRIENDS", "ONLY_ME"}) {
            JSONObject body = json("title", privacy + " Meal", "privacy", privacy, "cover_image_url", "/uploads/fixture.png")
                    .put("ingredients", new JSONArray().put(new JSONObject().put("name", "Rice").put("amount", 1).put("unit", "cup")))
                    .put("steps", new JSONArray().put(new JSONObject().put("step_number", 1).put("instruction", "Cook rice")));
            assertEquals(201, authed("/api/recipes", "POST", body, friend.getString("token")).status);
        }
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            Frame25MyProfileActivity owner = screen(Frame25MyProfileActivity.class);
            waitText(owner, R.id.tvProfileUsername, "@" + username);
            click(owner, R.id.menu_friends);
            Frame27FriendsActivity list = screen(Frame27FriendsActivity.class);
            clickText(list, friend.getString("name"));
            Frame25MyProfileActivity profile = screen(Frame25MyProfileActivity.class);
            waitText(profile, R.id.tvProfileUsername, "@" + friend.getString("username"));
            AtomicBoolean postsReady = new AtomicBoolean();
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!postsReady.get() && System.nanoTime() < end) {
                main(() -> {
                    android.widget.LinearLayout posts = profile.findViewById(R.id.profile_posts);
                    postsReady.set(posts.getChildCount() == 1 && ((TextView)posts.getChildAt(0)).getText().toString().contains("PUBLIC Meal"));
                });
                if (!postsReady.get()) Thread.sleep(50);
            }
            assertTrue("Public profile posts did not load", postsReady.get());
            main(() -> {
                assertEquals(View.GONE, profile.findViewById(R.id.menu_bio).getVisibility());
                assertEquals(View.GONE, profile.findViewById(R.id.menu_create_recipe).getVisibility());
                absent(profile, "menu_following", "menu_messages", "menu_notifications");
                for (View view : TreeIterables.breadthFirstViewTraversal(profile.getWindow().getDecorView()))
                    if (view instanceof TextView) {
                        String text = ((TextView)view).getText().toString();
                        assertFalse(text.contains("ONLY_ME Meal") || text.contains("FRIENDS Meal"));
                        assertFalse(text.contains(friend.optString("email", "@never-display-private-email")));
                    }
            });
            Espresso.pressBack();
            screen(Frame27FriendsActivity.class);
            clickText(list, friend.getString("name"));
            Frame25MyProfileActivity again = screen(Frame25MyProfileActivity.class);
            waitText(again, R.id.tvProfileUsername, "@" + friend.getString("username"));
            click(again, R.id.btnBack);
            screen(Frame27FriendsActivity.class);
            clickText(list, "‹");
            waitText(screen(Frame25MyProfileActivity.class), R.id.tvProfileUsername, "@" + username);
        }
    }

    @Test public void switchingProfilesDoesNotLeakPreviousDataOrOwnerControls() throws Exception {
        JSONObject first = other("first"), second = other("second");
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            Frame25MyProfileActivity profile = screen(Frame25MyProfileActivity.class);
            waitText(profile, R.id.tvProfileUsername, "@" + username);
            scenario.onActivity(a -> {
                a.startActivity(Frame25MyProfileActivity.createIntent(a, first.optInt("id")).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                a.startActivity(Frame25MyProfileActivity.createIntent(a, second.optInt("id")).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            });
            waitText(profile, R.id.tvProfileUsername, "@" + second.getString("username"));
            main(() -> assertEquals(View.GONE, profile.findViewById(R.id.menu_bio).getVisibility()));
            scenario.onActivity(a -> a.startActivity(Frame25MyProfileActivity.createIntent(a).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)));
            waitText(profile, R.id.tvProfileUsername, "@" + username);
            main(() -> assertEquals(View.VISIBLE, profile.findViewById(R.id.menu_bio).getVisibility()));
        }
    }

    @Test public void settingsRetainedMenusBackAndActivityHeaderRefreshWork() throws Exception {
        try (ActivityScenario<ManHinhChinhActivity> scenario = ActivityScenario.launch(ManHinhChinhActivity.class)) {
            ManHinhChinhActivity home = screen(ManHinhChinhActivity.class);
            main(() -> absent(home, "btnNotification"));
            click(home, R.id.btnQuickSettings);
            Frame7SettingActivity settings = screen(Frame7SettingActivity.class);
            main(() -> absent(settings, "tvAppOptionsHeader", "switchNotification", "switchDarkMode", "btnLanguage", "btnSupport"));
            click(settings, R.id.btnProfile);
            Frame15ProfileDetails initialDetails = screen(Frame15ProfileDetails.class);
            waitText(initialDetails, R.id.etUsername, "Live Test User");
            main(() -> absent(initialDetails, "btnChangePasswordRow"));
            click(initialDetails, R.id.btnBack);
            assertSame(settings, screen(Frame7SettingActivity.class));
            click(settings, R.id.btnActivity);
            Frame10Myactivity activity = screen(Frame10Myactivity.class);
            waitText(activity, R.id.tvUserName, "Live Test User");
            main(() -> {
                assertNotNull(activity.findViewById(R.id.ivUserAvatar));
                absent(activity, "tvUserEmail", "tvBadgeTitle", "tvBadgeDesc", "ivBadgeIcon", "btnReviews");
            });
            click(activity, R.id.btnSavedRecipes);
            click(screen(Frame14SavedList.class), R.id.btnBack);
            assertSame(activity, screen(Frame10Myactivity.class));
            click(activity, R.id.btnCookingCalendar);
            screen(Frame13CookingSchedule.class);
            Espresso.pressBack();
            assertSame(activity, screen(Frame10Myactivity.class));
            click(activity, R.id.btnFavoriteRecipes);
            click(screen(Frame12FavoritesList.class), R.id.btnBack);
            assertSame(activity, screen(Frame10Myactivity.class));
            click(activity, R.id.btnEditHeader);
            Frame15ProfileDetails details = screen(Frame15ProfileDetails.class);
            click(details, R.id.ivEditUsername);
            Frame16ChangeAccountName editor = screen(Frame16ChangeAccountName.class);
            ready(editor, R.id.btnSaveName);
            main(() -> { input(editor, R.id.etNewAccountName, "Activity Updated Name"); editor.findViewById(R.id.btnSaveName).performClick(); });
            click(screen(Frame15ProfileDetails.class), R.id.btnBack);
            waitText(screen(Frame10Myactivity.class), R.id.tvUserName, "Activity Updated Name");
            Espresso.pressBack();
            assertSame(settings, screen(Frame7SettingActivity.class));
            click(settings, R.id.btnBack);
            assertSame(home, screen(ManHinhChinhActivity.class));
            assertEquals(200, authed("/api/profile/me", "GET", null, token).status);
        }
    }

    @Test public void cancellingProfileEditDoesNotSaveUnsavedValues() throws Exception {
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            Frame25MyProfileActivity profile = screen(Frame25MyProfileActivity.class);
            waitText(profile, R.id.tvProfileFullName, "Live Test User");
            click(profile, R.id.menu_bio);
            Frame26BioActivity editor = screen(Frame26BioActivity.class);
            ready(editor, R.id.btnSubmit);
            main(() -> input(editor, R.id.edtFullname, "Unsaved Name"));
            click(editor, R.id.btnBack);
            waitText(screen(Frame25MyProfileActivity.class), R.id.tvProfileFullName, "Live Test User");
            click(profile, R.id.menu_bio);
            Frame26BioActivity second = screen(Frame26BioActivity.class);
            ready(second, R.id.btnSubmit);
            main(() -> input(second, R.id.edtFullname, "Also Unsaved"));
            Espresso.closeSoftKeyboard();
            Espresso.pressBack();
            waitText(screen(Frame25MyProfileActivity.class), R.id.tvProfileFullName, "Live Test User");
            assertEquals("Live Test User", authed("/api/profile/me", "GET", null, token).json.getString("full_name"));
        }
    }
}
