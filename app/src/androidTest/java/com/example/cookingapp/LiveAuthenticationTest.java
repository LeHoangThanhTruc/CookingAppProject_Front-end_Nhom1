package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

/** Requires the isolated local API harness. */
@RunWith(AndroidJUnit4.class)
public class LiveAuthenticationTest extends LiveBackendTestSupport {
    @Test public void registrationValidatesRequiredFieldsConfirmationTermsAndDuplicates() throws Exception {
        try (ActivityScenario<LoginActivity> start = ActivityScenario.launch(LoginActivity.class)) {
            start.onActivity(a -> a.findViewById(R.id.tvRegister).performClick());
            RegisterActivity register = screen(RegisterActivity.class);
            main(() -> {
                register.findViewById(R.id.btnRegister).performClick();
                assertNotNull(((EditText)register.findViewById(R.id.edtUsername)).getError());
                input(register, R.id.edtUsername, username);
                input(register, R.id.edtFullname, "Live Test User");
                input(register, R.id.edtEmail, email);
                input(register, R.id.edtPhone, phone);
                input(register, R.id.edtPassword, FIXTURE_PASSWORD);
                input(register, R.id.edtConfirmPassword, "MismatchPassword");
                register.findViewById(R.id.btnRegister).performClick();
                assertNotNull(((EditText)register.findViewById(R.id.edtConfirmPassword)).getError());
                input(register, R.id.edtConfirmPassword, FIXTURE_PASSWORD);
                ((CheckBox)register.findViewById(R.id.chkTerms)).setChecked(false);
                register.findViewById(R.id.btnRegister).performClick();
            });
            assertEquals("Terms must prevent account creation", 401, login(email, FIXTURE_PASSWORD).status);
            main(() -> {
                ((CheckBox)register.findViewById(R.id.chkTerms)).setChecked(true);
                register.findViewById(R.id.btnRegister).performClick();
            });
            screen(LoginActivity.class);
            assertEquals(200, login(email, FIXTURE_PASSWORD).status);
            assertEquals(409, api("/api/auth/register", json("username", username,
                    "email", email, "phone_number", phone, "password", FIXTURE_PASSWORD)).status);
        }
    }

    @Test public void loginIdentifiersWrongPasswordLogoutAndBackWork() throws Exception {
        registerFixture();
        for (String identifier : new String[]{email, username}) {
            try (ActivityScenario<LoginActivity> start = ActivityScenario.launch(LoginActivity.class)) {
                start.onActivity(a -> {
                    input(a, R.id.edtLoginIdentifier, identifier);
                    input(a, R.id.edtPassword, "IncorrectPassword");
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
                assertEquals(200, request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/api/profile/me", "GET", null,
                        SessionManager.getAccessToken(context)).status);
                main(() -> home.findViewById(R.id.btnQuickSettings).performClick());
                Frame7SettingActivity settings = screen(Frame7SettingActivity.class);
                main(() -> settings.findViewById(R.id.btnLogOut).performClick());
                androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(android.R.id.button1))
                        .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                        .perform(new androidx.test.espresso.ViewAction() {
                            @Override public org.hamcrest.Matcher<android.view.View> getConstraints() {
                                return androidx.test.espresso.matcher.ViewMatchers.isDisplayed();
                            }
                            @Override public String getDescription() { return "confirm logout on the native dialog"; }
                            @Override public void perform(androidx.test.espresso.UiController controller, android.view.View view) {
                                view.performClick();
                                controller.loopMainThreadUntilIdle();
                            }
                        });
                assertFalse("Logout did not clear the local session", SessionManager.hasAccessToken(context));
                screen(LoginActivity.class);
                assertFalse(SessionManager.hasAccessToken(context));
                androidx.test.espresso.Espresso.pressBackUnconditionally();
                main(() -> {
                    for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                        assertFalse("Back returned to authenticated home", a instanceof ManHinhChinhActivity);
                });
            }
        }
    }

    @Test public void expiredAccessTokenReturnsHomeToLogin() throws Exception {
        registerFixture();
        String expired = control("/expired-access?email=" + URLEncoder.encode(email, "UTF-8"), null).json.getString("access_token");
        SessionManager.saveAccessToken(context, expired);
        try (ActivityScenario<ManHinhChinhActivity> ignored = ActivityScenario.launch(ManHinhChinhActivity.class)) {
            screen(LoginActivity.class);
            assertFalse(SessionManager.hasAccessToken(context));
        }
    }

    @Test public void forgottenPasswordWorksThroughUiAndInvalidatesOldPassword() throws Exception {
        registerFixture();
        SessionManager.saveAccessToken(context, login(email, FIXTURE_PASSWORD).json.getString("access_token"));
        try (ActivityScenario<LoginActivity> start = ActivityScenario.launch(LoginActivity.class)) {
            start.onActivity(a -> a.findViewById(R.id.tvForgotPassword).performClick());
            ForgotPasswordActivity forgot = screen(ForgotPasswordActivity.class);
            main(() -> { input(forgot, R.id.edtRecoveryEmail, email); forgot.findViewById(R.id.btnSubmit).performClick(); });
            Frame18EnterGmailOTP otpScreen = screen(Frame18EnterGmailOTP.class);
            String otp = mailbox().getString("otp");
            main(() -> { input(otpScreen, R.id.edtOtp, otp); otpScreen.findViewById(R.id.btnNextOtp).performClick(); });
            ResetPasswordActivity reset = screen(ResetPasswordActivity.class);
            main(() -> {
                input(reset, R.id.edtNewPassword, NEW_FIXTURE_PASSWORD);
                input(reset, R.id.edtConfirmPassword, "MismatchPassword");
                reset.findViewById(R.id.btnSubmitReset).performClick();
                assertNotNull(((EditText)reset.findViewById(R.id.edtConfirmPassword)).getError());
                input(reset, R.id.edtConfirmPassword, NEW_FIXTURE_PASSWORD);
                reset.findViewById(R.id.btnSubmitReset).performClick();
            });
            screen(LoginActivity.class);
            assertFalse(SessionManager.hasAccessToken(context));
            assertEquals(401, login(email, FIXTURE_PASSWORD).status);
            assertEquals(200, login(email, NEW_FIXTURE_PASSWORD).status);
        }
    }

    @Test public void otpExpiryLockoutResendAndResetTokenReuseAreEnforced() throws Exception {
        registerFixture();
        String otp = sendOtp();
        String wrong = otp.equals("000000") ? "111111" : "000000";
        assertEquals(400, verify(wrong).status);
        int sent = mailbox().getInt("sent_count");
        api("/api/auth/forgot-password", json("identifier", email));
        assertEquals(sent, mailbox().getInt("sent_count"));
        Result verified = verify(otp);
        assertEquals(200, verified.status);
        assertEquals(400, verify(otp).status);
        String resetToken = verified.json.getString("reset_token");
        String expiredReset = control("/expire-reset", json("reset_token", resetToken)).json.getString("reset_token");
        assertEquals(400, api("/api/auth/reset-password", json("reset_token", expiredReset, "new_password", NEW_FIXTURE_PASSWORD)).status);
        assertEquals(200, api("/api/auth/reset-password", json("reset_token", resetToken, "new_password", NEW_FIXTURE_PASSWORD)).status);
        assertEquals(400, api("/api/auth/reset-password", json("reset_token", resetToken, "new_password", FIXTURE_PASSWORD)).status);
        control("/allow-resend", json("email", email));
        otp = sendOtp();
        wrong = otp.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) assertEquals(400, verify(wrong).status);
        assertEquals(400, verify(otp).status);
        control("/allow-resend", json("email", email));
        otp = sendOtp();
        control("/expire-otp", json("email", email));
        assertEquals(400, verify(otp).status);
        control("/allow-resend", json("email", email));
        otp = sendOtp();
        assertEquals(200, verify(otp).status);
        assertEquals(sent + 3, mailbox().getInt("sent_count"));
    }

    @Test public void resetRejectsPhoneAndDoesNotRevealUnknownEmail() throws Exception {
        registerFixture();
        Result known = api("/api/auth/forgot-password", json("identifier", email));
        Result unknown = api("/api/auth/forgot-password", json("identifier", "unknown-" + email));
        assertEquals(200, known.status);
        assertEquals(200, unknown.status);
        assertEquals(known.json.getString("message"), unknown.json.getString("message"));
        assertEquals(400, api("/api/auth/forgot-password", json("identifier", phone)).status);
    }
}
