package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveNamePhoneTest extends LiveBackendTestSupport {
    private String token;
    @Before public void owner() throws Exception {
        registerFixture();
        token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
    }
    private JSONObject profile() throws Exception {
        Result result = request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null, token);
        assertEquals(200, result.status);
        return result.json;
    }
    private void text(Activity a, int id, String expected) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> found.set(expected.contentEquals(((TextView)a.findViewById(id)).getText())));
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("Expected data not displayed for " + id);
    }
    @Test public void displayNameValidatesSavesAndRefreshesWithoutChangingUsername() throws Exception {
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            Frame15ProfileDetails details = screen(Frame15ProfileDetails.class);
            text(details, R.id.etUsername, "Live Test User");
            main(() -> details.findViewById(R.id.ivEditUsername).performClick());
            Frame16ChangeAccountName edit = screen(Frame16ChangeAccountName.class);
            ready(edit, R.id.btnSaveName);
            text(edit, R.id.etNewAccountName, "Live Test User");
            main(() -> {
                for (String invalid : new String[]{"", "ab", "1234567890123456789012345678901"}) {
                    input(edit, R.id.etNewAccountName, invalid);
                    edit.findViewById(R.id.btnSaveName).performClick();
                    assertNotNull(((TextView)edit.findViewById(R.id.etNewAccountName)).getError());
                }
                input(edit, R.id.etNewAccountName, "  Bếp Nhà Mới  ");
                edit.findViewById(R.id.btnSaveName).performClick();
            });
            text(screen(Frame15ProfileDetails.class), R.id.etUsername, "Bếp Nhà Mới");
            JSONObject saved = profile();
            assertEquals("Bếp Nhà Mới", saved.getString("full_name"));
            assertEquals(username, saved.getString("username"));
            assertEquals(email, saved.getString("email"));
            assertEquals(phone, saved.getString("phone_number"));
            scenario.recreate();
            text(screen(Frame15ProfileDetails.class), R.id.etUsername, "Bếp Nhà Mới");
        }
        try (ActivityScenario<Frame25MyProfileActivity> shared = ActivityScenario.launch(Frame25MyProfileActivity.class)) {
            text(screen(Frame25MyProfileActivity.class), R.id.tvProfileFullName, "Bếp Nhà Mới");
        }
        try (ActivityScenario<Frame10Myactivity> dashboard = ActivityScenario.launch(Frame10Myactivity.class)) {
            text(screen(Frame10Myactivity.class), R.id.tvUserName, "Bếp Nhà Mới");
        }
        try (ActivityScenario<Frame7SettingActivity> settings = ActivityScenario.launch(Frame7SettingActivity.class)) {
            text(screen(Frame7SettingActivity.class), R.id.tvSubtitle, "Quản lý tài khoản của Bếp Nhà Mới");
        }
        assertEquals(200, login(username, FIXTURE_PASSWORD).status);
    }
    @Test public void phoneRejectsInvalidAndDuplicateThenSavesContactOnly() throws Exception {
        String taken = "08" + phone.substring(2);
        String duplicateFormatted = "+84 " + taken.substring(1);
        assertEquals(201, api("/api/auth/register", json("username", username + "other", "email", username + "other@example.com",
                "full_name", "Other User", "phone_number", taken, "password", FIXTURE_PASSWORD)).status);
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            Frame15ProfileDetails details = screen(Frame15ProfileDetails.class);
            text(details, R.id.etPhone, phone);
            main(() -> details.findViewById(R.id.ivEditPhone).performClick());
            Frame19ChangePhoneNumber edit = screen(Frame19ChangePhoneNumber.class);
            ready(edit, R.id.btnNext);
            text(edit, R.id.etNewPhone, phone);
            main(() -> {
                int checkbox = edit.getResources().getIdentifier("cbLogoutOtherDevices", "id", edit.getPackageName());
                assertTrue(checkbox == 0 || edit.findViewById(checkbox) == null);
                input(edit, R.id.etNewPhone, "abc123");
                edit.findViewById(R.id.btnNext).performClick();
                assertNotNull(((TextView)edit.findViewById(R.id.etNewPhone)).getError());
                input(edit, R.id.etNewPhone, duplicateFormatted);
                edit.findViewById(R.id.btnNext).performClick();
            });
            ready(edit, R.id.btnNext);
            assertEquals(phone, profile().getString("phone_number"));
            text(edit, R.id.etNewPhone, duplicateFormatted);
            String newPhone = "+847" + phone.substring(2);
            String formatted = newPhone.substring(0, 5) + " " + newPhone.substring(5);
            final String savedPhone = newPhone;
            main(() -> { input(edit, R.id.etNewPhone, formatted); edit.findViewById(R.id.btnNext).performClick(); });
            text(screen(Frame15ProfileDetails.class), R.id.etPhone, savedPhone);
            JSONObject saved = profile();
            assertEquals(savedPhone, saved.getString("phone_number"));
            assertEquals("Live Test User", saved.getString("full_name"));
            assertEquals(username, saved.getString("username"));
            assertEquals(email, saved.getString("email"));
            assertEquals(401, login(savedPhone, FIXTURE_PASSWORD).status);
            assertEquals(401, login("0" + savedPhone.substring(3), FIXTURE_PASSWORD).status);
            assertEquals(400, api("/api/auth/forgot-password", json("identifier", savedPhone)).status);
            assertEquals(200, login(email, FIXTURE_PASSWORD).status);
            scenario.recreate();
            text(screen(Frame15ProfileDetails.class), R.id.etPhone, savedPhone);
        }
        try (ActivityScenario<Frame26BioActivity> bio = ActivityScenario.launch(Frame26BioActivity.class)) {
            text(screen(Frame26BioActivity.class), R.id.edtPhone, "+847" + phone.substring(2));
            text(screen(Frame26BioActivity.class), R.id.edtEmail, email);
        }
    }
    @Test public void cancellingAndRecreatingEditorsPreservesDraftButDoesNotSave() throws Exception {
        try (ActivityScenario<Frame16ChangeAccountName> scenario = ActivityScenario.launch(Frame16ChangeAccountName.class)) {
            Frame16ChangeAccountName edit = screen(Frame16ChangeAccountName.class);
            ready(edit, R.id.btnSaveName);
            main(() -> input(edit, R.id.etNewAccountName, "Unsaved Draft"));
            scenario.recreate();
            Frame16ChangeAccountName recreated = screen(Frame16ChangeAccountName.class);
            ready(recreated, R.id.btnSaveName);
            text(recreated, R.id.etNewAccountName, "Unsaved Draft");
            main(() -> recreated.findViewById(R.id.btnBack).performClick());
        }
        assertEquals("Live Test User", profile().getString("full_name"));
        try (ActivityScenario<Frame19ChangePhoneNumber> scenario = ActivityScenario.launch(Frame19ChangePhoneNumber.class)) {
            Frame19ChangePhoneNumber edit = screen(Frame19ChangePhoneNumber.class);
            ready(edit, R.id.btnNext);
            main(() -> input(edit, R.id.etNewPhone, "0911111111"));
            androidx.test.espresso.Espresso.closeSoftKeyboard();
            androidx.test.espresso.Espresso.pressBackUnconditionally();
        }
        assertEquals(phone, profile().getString("phone_number"));
    }
}
