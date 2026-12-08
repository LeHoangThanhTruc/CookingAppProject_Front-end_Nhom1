package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.widget.EditText;
import android.widget.CheckBox;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.mockwebserver.*;
import org.junit.*;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AuthenticationNavigationTest {
    private MockWebServer server;
    private Context context;
    @Before public void setup() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionManager.clear(context);
        server = new MockWebServer();
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                String path = request.getPath();
                String body = "{\"message\":\"ok\",\"status\":\"success\"}";
                if (path.equals("/api/auth/login")) body = "{\"access_token\":\"test-session\",\"user\":{\"id\":1}}";
                if (path.equals("/api/auth/verify-otp")) body = "{\"reset_token\":\"test-reset-session\"}";
                if (path.equals("/api/profile/me")) body = "{\"id\":1,\"username\":\"owner\",\"full_name\":\"Owner\",\"email\":\"owner@example.com\"}";
                if (path.startsWith("/api/posts/feed")) body = "{\"status\":\"success\",\"data\":[]}";
                return new MockResponse().setHeader("Content-Type", "application/json").setBody(body);
            }
        });
        server.start(18080);
    }
    @After public void cleanup() throws Exception {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Activity activity : new ArrayList<>(ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))) activity.finish();
        });
        SessionManager.clear(context);
        server.shutdown();
    }
    private <T extends Activity> T waitScreen(Class<T> type) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < end) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                    if (type.isInstance(activity)) result.set(type.cast(activity));
            });
            if (result.get() != null) return result.get();
            Thread.sleep(50);
        }
        throw new AssertionError("Screen did not open: " + type.getSimpleName());
    }
    private void input(Activity activity, int id, String value) {
        ((EditText)activity.findViewById(id)).setText(value);
    }
    private void main(Runnable work) { InstrumentationRegistry.getInstrumentation().runOnMainSync(work); }

    @Test public void registrationLoginAndSettingsBackWork() throws Exception {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            scenario.onActivity(a -> a.findViewById(R.id.tvRegister).performClick());
            RegisterActivity register = waitScreen(RegisterActivity.class);
            main(() -> {
                input(register, R.id.edtUsername, "testowner");
                input(register, R.id.edtFullname, "Test Owner");
                input(register, R.id.edtEmail, "owner@example.com");
                input(register, R.id.edtPhone, "0901234567");
                input(register, R.id.edtPassword, "test-password-123");
                input(register, R.id.edtConfirmPassword, "test-password-123");
                ((CheckBox)register.findViewById(R.id.chkTerms)).setChecked(true);
                register.findViewById(R.id.btnRegister).performClick();
            });
            LoginActivity login = waitScreen(LoginActivity.class);
            main(() -> {
                input(login, R.id.edtLoginIdentifier, "owner@example.com");
                input(login, R.id.edtPassword, "test-password-123");
                login.findViewById(R.id.btnDangNhap).performClick();
            });
            ManHinhChinhActivity home = waitScreen(ManHinhChinhActivity.class);
            assertTrue(SessionManager.hasAccessToken(context));
            main(() -> home.findViewById(R.id.btnQuickSettings).performClick());
            Frame7SettingActivity settings = waitScreen(Frame7SettingActivity.class);
            main(() -> settings.findViewById(R.id.btnProfile).performClick());
            Frame15ProfileDetails details = waitScreen(Frame15ProfileDetails.class);
            main(() -> details.findViewById(R.id.btnBack).performClick());
            waitScreen(Frame7SettingActivity.class);
            main(() -> settings.findViewById(R.id.btnBack).performClick());
            waitScreen(ManHinhChinhActivity.class);
        }
    }

    @Test public void forgottenPasswordUsesEmailOtpAndReturnsToLogin() throws Exception {
        SessionManager.saveAccessToken(context, "old-test-session");
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            scenario.onActivity(a -> a.findViewById(R.id.tvForgotPassword).performClick());
            ForgotPasswordActivity forgot = waitScreen(ForgotPasswordActivity.class);
            main(() -> {
                input(forgot, R.id.edtRecoveryEmail, "owner@example.com");
                forgot.findViewById(R.id.btnSubmit).performClick();
            });
            Frame18EnterGmailOTP otp = waitScreen(Frame18EnterGmailOTP.class);
            main(() -> {
                input(otp, R.id.edtOtp, "123456");
                otp.findViewById(R.id.btnNextOtp).performClick();
            });
            ResetPasswordActivity reset = waitScreen(ResetPasswordActivity.class);
            main(() -> {
                input(reset, R.id.edtNewPassword, "test-password-456");
                input(reset, R.id.edtConfirmPassword, "test-password-456");
                reset.findViewById(R.id.btnSubmitReset).performClick();
            });
            waitScreen(LoginActivity.class);
            assertFalse(SessionManager.hasAccessToken(context));
        }
    }
}
