package com.example.cookingapp;

import static org.junit.Assert.*;
import android.content.Context;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.mockwebserver.*;
import okhttp3.ResponseBody;
import retrofit2.Response;

@RunWith(AndroidJUnit4.class)
public class SettingsProfileConnectionTest {
    private Context context;
    private MockWebServer server;
    @Before public void setup() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionManager.saveAccessToken(context, "settings-test");
        server = new MockWebServer();
        server.start(18080);
    }
    @After public void cleanup() throws Exception {
        server.shutdown();
        SessionManager.clear(context);
    }
    @Test public void profileLoadsDisplayNameAndOpensPhoneScreen() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"id\":1,\"username\":\"login-name\",\"full_name\":\"Display Name\",\"email\":\"test@example.com\",\"phone_number\":\"0912345678\"}")
                .setHeader("Content-Type", "application/json"));
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            AtomicBoolean loaded = new AtomicBoolean();
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!loaded.get() && System.nanoTime() < end) {
                scenario.onActivity(a -> loaded.set("Display Name".contentEquals(((TextView)a.findViewById(R.id.etUsername)).getText())));
                if (!loaded.get()) Thread.sleep(50);
            }
            assertTrue("Display name was not loaded", loaded.get());
            RecordedRequest request = server.takeRequest(5, TimeUnit.SECONDS);
            assertNotNull(request);
            assertEquals("/api/profile/me", request.getPath());
            assertEquals("Bearer settings-test", request.getHeader("Authorization"));
            scenario.onActivity(a -> {
                assertEquals("test@example.com", ((TextView)a.findViewById(R.id.etGmail)).getText().toString());
                assertNull(a.findViewById(a.getResources().getIdentifier("btnChangePasswordRow", "id", a.getPackageName())));
                a.findViewById(R.id.ivEditPhone).performClick();
            });
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.etNewPhone))
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
            androidx.test.espresso.Espresso.pressBack();
        }
    }
    @Test public void unauthorizedRequestClearsSessionAndOpensLogin() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"detail\":\"Expired\"}"));
        try (ActivityScenario<Frame15ProfileDetails> scenario = ActivityScenario.launch(Frame15ProfileDetails.class)) {
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS));
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (SessionManager.hasAccessToken(context) && System.nanoTime() < end) Thread.sleep(50);
            assertFalse(SessionManager.hasAccessToken(context));
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.edtLoginIdentifier))
                    .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
        }
    }
    @Test public void oldUnauthorizedResponseDoesNotClearNewLogin() {
        SessionManager.saveAccessToken(context, "new-session");
        SessionManager.onUnauthorized(context, "old-session");
        assertEquals("new-session", SessionManager.getAccessToken(context));
    }
    @Test public void validationErrorUsesBackendMessage() {
        Response<?> response = Response.error(422, ResponseBody.create(okhttp3.MediaType.parse("application/json"),
                "{\"detail\":[{\"loc\":[\"body\",\"full_name\"],\"msg\":\"Tên không hợp lệ\"}]}"));
        assertEquals("Tên không hợp lệ", ApiErrorUtils.message(response, "Fallback"));
    }
}
