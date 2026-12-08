package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.net.URLEncoder;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LiveEmailChangeTest extends LiveBackendTestSupport {
    private String token;
    @Before public void owner() throws Exception {
        registerFixture();
        token = login(email, FIXTURE_PASSWORD).json.getString("access_token");
        SessionManager.saveAccessToken(context, token);
    }
    private JSONObject profile() throws Exception {
        return request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null, token).json;
    }
    private String code(String address) throws Exception {
        return control("/mailbox?email=" + URLEncoder.encode(address, "UTF-8"), null).json.getString("otp");
    }
    private void text(Activity activity, int id, String value) throws Exception {
        AtomicBoolean found = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> found.set(value.contentEquals(((TextView)activity.findViewById(id)).getText())));
            if (found.get()) return;
            Thread.sleep(50);
        }
        fail("Expected email data did not load");
    }
    private Frame18EnterGmailOTP begin(Frame15ProfileDetails details) throws Exception {
        text(details, R.id.etGmail, email);
        main(() -> details.findViewById(R.id.ivEditGmail).performClick());
        Frame17ChangeGmailAddress editor = screen(Frame17ChangeGmailAddress.class);
        ready(editor, R.id.btnNext);
        main(() -> {
            assertFalse(editor.findViewById(R.id.etNewEmail).isEnabled());
            editor.findViewById(R.id.btnNext).performClick();
        });
        Frame18EnterGmailOTP otp = screen(Frame18EnterGmailOTP.class);
        text(otp, R.id.tvEmailTarget, email);
        return otp;
    }
    @Test public void bothEmailOtpsCompleteThroughUiAndProfileRefreshes() throws Exception {
        String target = "changed-" + email;
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            Frame18EnterGmailOTP old = begin(screen(Frame15ProfileDetails.class));
            String currentCode = code(email);
            String wrong = currentCode.equals("000000") ? "111111" : "000000";
            main(() -> {
                input(old, R.id.edtOtp, wrong);
                old.findViewById(R.id.btnNextOtp).performClick();
            });
            ready(old, R.id.btnNextOtp);
            assertEquals(email, profile().getString("email"));
            main(() -> {
                assertNotNull(((TextView)old.findViewById(R.id.edtOtp)).getError());
                input(old, R.id.edtOtp, currentCode);
                old.findViewById(R.id.btnNextOtp).performClick();
            });
            Frame17ChangeGmailAddress editor = screen(Frame17ChangeGmailAddress.class);
            main(() -> {
                assertTrue(editor.findViewById(R.id.etNewEmail).isEnabled());
                input(editor, R.id.etNewEmail, email);
                editor.findViewById(R.id.btnNext).performClick();
                assertNotNull(((TextView)editor.findViewById(R.id.etNewEmail)).getError());
                input(editor, R.id.etNewEmail, target);
                ((CheckBox)editor.findViewById(R.id.cbNewsletter)).setChecked(true);
                editor.findViewById(R.id.btnNext).performClick();
            });
            Frame18EnterGmailOTP fresh = screen(Frame18EnterGmailOTP.class);
            text(fresh, R.id.tvEmailTarget, target);
            assertEquals(email, profile().getString("email"));
            String newCode = code(target);
            main(() -> { input(fresh, R.id.edtOtp, newCode); fresh.findViewById(R.id.btnNextOtp).performClick(); });
            text(screen(Frame15ProfileDetails.class), R.id.etGmail, target);
            assertEquals(target, profile().getString("email"));
            assertTrue(profile().getBoolean("newsletter_opt_in"));
            assertEquals(401, login(email, FIXTURE_PASSWORD).status);
            assertEquals(200, login(target, FIXTURE_PASSWORD).status);
            scenario.recreate();
            text(screen(Frame15ProfileDetails.class), R.id.etGmail, target);
        }
        try (ActivityScenario<Frame26BioActivity> bio = ActivityScenario.launch(Frame26BioActivity.class)) {
            text(screen(Frame26BioActivity.class), R.id.edtEmail, target);
            text(screen(Frame26BioActivity.class), R.id.edtPhone, phone);
        }
    }
    @Test public void cancellingNewEmailVerificationKeepsOriginalEmail() throws Exception {
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            Frame18EnterGmailOTP old = begin(screen(Frame15ProfileDetails.class));
            String currentCode = code(email);
            main(() -> { input(old, R.id.edtOtp, currentCode); old.findViewById(R.id.btnNextOtp).performClick(); });
            Frame17ChangeGmailAddress editor = screen(Frame17ChangeGmailAddress.class);
            main(() -> { input(editor, R.id.etNewEmail, "cancel-" + email); editor.findViewById(R.id.btnNext).performClick(); });
            Frame18EnterGmailOTP fresh = screen(Frame18EnterGmailOTP.class);
            main(() -> fresh.findViewById(R.id.btnBack).performClick());
            Frame17ChangeGmailAddress current = screen(Frame17ChangeGmailAddress.class);
            text(current, R.id.etNewEmail, email);
            main(() -> current.findViewById(R.id.btnBack).performClick());
            text(screen(Frame15ProfileDetails.class), R.id.etGmail, email);
            assertEquals(email, profile().getString("email"));
        }
    }
}
