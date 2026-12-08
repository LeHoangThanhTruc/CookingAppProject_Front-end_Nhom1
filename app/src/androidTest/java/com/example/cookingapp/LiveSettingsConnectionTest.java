package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.provider.MediaStore;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.net.URLEncoder;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.*;
import org.junit.runner.RunWith;

/** Real HTTP and SQLite; run with tests/run_local_backend.py on the host. */
@RunWith(AndroidJUnit4.class)
public class LiveSettingsConnectionTest extends LiveBackendTestSupport {
    private android.app.UiAutomation automation() {
        return androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getUiAutomation();
    }
    private android.view.accessibility.AccessibilityNodeInfo waitPicker() throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            android.view.accessibility.AccessibilityNodeInfo root = automation().getRootInActiveWindow();
            if (root != null && root.getPackageName() != null &&
                    (root.getPackageName().toString().contains("photopicker") ||
                     root.getPackageName().toString().contains("providers.media") ||
                     root.getPackageName().toString().contains("documentsui"))) return root;
            Thread.sleep(100);
        }
        throw new AssertionError("Android image picker did not open");
    }
    private android.view.accessibility.AccessibilityNodeInfo findImage(android.view.accessibility.AccessibilityNodeInfo node) {
        if (node == null) return null;
        String id = node.getViewIdResourceName();
        String desc = String.valueOf(node.getContentDescription());
        if ((id != null && (id.endsWith("/icon_thumbnail") || id.endsWith("/thumbnail"))) ||
                desc.contains("settings-avatar-") || desc.startsWith("Photo taken") || desc.startsWith("Photo, ")) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            android.view.accessibility.AccessibilityNodeInfo found = findImage(node.getChild(i));
            if (found != null) return found;
        }
        return null;
    }
    private String describe(android.view.accessibility.AccessibilityNodeInfo node) {
        if (node == null) return "";
        StringBuilder out = new StringBuilder().append(node.getViewIdResourceName()).append(" ")
                .append(node.getText()).append(" ").append(node.getContentDescription()).append("\n");
        for (int i = 0; i < node.getChildCount(); i++) out.append(describe(node.getChild(i)));
        return out.toString();
    }
    private void waitText(Activity activity, int id, String value) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> found.set(value.contentEquals(((TextView)activity.findViewById(id)).getText())));
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("Profile field did not load: " + id);
    }
    private void waitAvatar(Activity activity) throws Exception {
        waitAvatar(activity, R.id.ivAvatar);
    }
    private void waitAvatar(Activity activity, int imageId) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> {
                android.graphics.drawable.Drawable drawable = ((ImageView)activity.findViewById(imageId)).getDrawable();
                if (drawable instanceof BitmapDrawable) {
                    Bitmap bitmap = ((BitmapDrawable)drawable).getBitmap();
                    int pixel = bitmap.getPixel(bitmap.getWidth()/2, bitmap.getHeight()/2);
                    found.set(Color.red(pixel) > 150 && Color.green(pixel) < 80);
                }
            });
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("Uploaded avatar did not load from backend");
    }
    @Test public void realLoginLoadsDetailsAndPhoneNavigation() throws Exception {
        registerFixture();
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            scenario.onActivity(a -> {
                input(a, R.id.edtLoginIdentifier, email);
                input(a, R.id.edtPassword, "WrongPassword123");
                a.findViewById(R.id.btnDangNhap).performClick();
            });
            LoginActivity login = screen(LoginActivity.class);
            ready(login, R.id.btnDangNhap);
            assertFalse(SessionManager.hasAccessToken(context));
            main(() -> {
                input(login, R.id.edtPassword, FIXTURE_PASSWORD);
                login.findViewById(R.id.btnDangNhap).performClick();
            });
            ManHinhChinhActivity home = screen(ManHinhChinhActivity.class);
            assertTrue(SessionManager.hasAccessToken(context));
            main(() -> home.findViewById(R.id.btnQuickSettings).performClick());
            Frame7SettingActivity settings = screen(Frame7SettingActivity.class);
            main(() -> settings.findViewById(R.id.btnProfile).performClick());
            Frame15ProfileDetails details = screen(Frame15ProfileDetails.class);
            waitText(details, R.id.etUsername, "Live Test User");
            waitText(details, R.id.etGmail, email);
            waitText(details, R.id.etPhone, phone);
            main(() -> {
                assertFalse(((TextView)details.findViewById(R.id.etUsername)).getText().toString().equals(username));
                int changePassword = details.getResources().getIdentifier("btnChangePasswordRow", "id", details.getPackageName());
                assertTrue(changePassword == 0 || details.findViewById(changePassword) == null);
                details.findViewById(R.id.ivEditPhone).performClick();
            });
            Frame19ChangePhoneNumber phoneScreen = screen(Frame19ChangePhoneNumber.class);
            main(() -> phoneScreen.findViewById(R.id.btnBack).performClick());
            assertSame(details, screen(Frame15ProfileDetails.class));
            main(() -> details.findViewById(R.id.btnBack).performClick());
            assertSame(settings, screen(Frame7SettingActivity.class));
        }
    }
    @Test public void expiredRealTokenRedirectsDetailsToLogin() throws Exception {
        registerFixture();
        String expired = control("/expired-access?email=" + URLEncoder.encode(email, "UTF-8"), null).json.getString("access_token");
        Result denied = request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null, expired);
        assertEquals(401, denied.status);
        SessionManager.saveAccessToken(context, expired);
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            screen(LoginActivity.class);
            assertFalse(SessionManager.hasAccessToken(context));
        }
    }
    @Test public void androidPickerCancelAndSelectionUploadToRealBackend() throws Exception {
        registerFixture();
        String token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "settings-avatar-" + username + ".png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        Uri image = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        assertNotNull(image);
        try {
            Bitmap bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.rgb(220, 32, 64));
            try (java.io.OutputStream out = context.getContentResolver().openOutputStream(image)) {
                assertNotNull(out);
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
            }
            bitmap.recycle();
            try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
                Frame15ProfileDetails details = screen(Frame15ProfileDetails.class);
                waitText(details, R.id.etUsername, "Live Test User");
                Result before = request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null, token);
                main(() -> details.findViewById(R.id.btnChangeAvatar).performClick());
                waitPicker();
                try (android.os.ParcelFileDescriptor command = automation().executeShellCommand("input keyevent 4")) {
                    try (java.io.FileInputStream input = new java.io.FileInputStream(command.getFileDescriptor())) {
                        while (input.read() != -1) { }
                    }
                }
                screen(Frame15ProfileDetails.class);
                ready(details, R.id.btnChangeAvatar);
                Result cancelled = request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null, token);
                assertEquals(before.json.optString("avatar_url"), cancelled.json.optString("avatar_url"));
                main(() -> details.findViewById(R.id.btnChangeAvatar).performClick());
                waitPicker();
                automation().waitForIdle(500, 5000);
                android.view.accessibility.AccessibilityNodeInfo selected = null;
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (selected == null && System.nanoTime() < deadline) {
                    selected = findImage(automation().getRootInActiveWindow());
                    if (selected == null) Thread.sleep(100);
                }
                assertNotNull("No image tile: " + describe(automation().getRootInActiveWindow()), selected);
                android.graphics.Rect bounds = new android.graphics.Rect();
                selected.getBoundsInScreen(bounds);
                assertFalse("Image tile has no visible bounds", bounds.isEmpty());
                try (android.os.ParcelFileDescriptor command = automation().executeShellCommand(
                        "input tap " + bounds.centerX() + " " + bounds.centerY())) {
                    try (java.io.FileInputStream input = new java.io.FileInputStream(command.getFileDescriptor())) {
                        while (input.read() != -1) { }
                    }
                }
                screen(Frame15ProfileDetails.class);
                ready(details, R.id.btnChangeAvatar);
                waitAvatar(details);
                Result profile = request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null, token);
                assertEquals(200, profile.status);
                assertTrue(profile.json.getString("avatar_url").startsWith("/uploads/"));
                scenario.recreate();
                waitAvatar(screen(Frame15ProfileDetails.class));
            }
            try (ActivityScenario<Frame15ProfileDetails> reopened = ActivityScenario.launch(Frame15ProfileDetails.class)) {
                waitAvatar(screen(Frame15ProfileDetails.class));
            }
            try (ActivityScenario<Frame25MyProfileActivity> shared = ActivityScenario.launch(Frame25MyProfileActivity.class)) {
                waitAvatar(screen(Frame25MyProfileActivity.class), R.id.ivProfileAvatar);
            }
            try (ActivityScenario<Frame10Myactivity> dashboard = ActivityScenario.launch(Frame10Myactivity.class)) {
                waitAvatar(screen(Frame10Myactivity.class), R.id.ivUserAvatar);
            }
            try (ActivityScenario<Frame13CookingSchedule> calendar = ActivityScenario.launch(Frame13CookingSchedule.class)) {
                waitAvatar(screen(Frame13CookingSchedule.class), R.id.btnAvatarHeader);
            }
        } finally {
            context.getContentResolver().delete(image, null, null);
        }
    }
}
