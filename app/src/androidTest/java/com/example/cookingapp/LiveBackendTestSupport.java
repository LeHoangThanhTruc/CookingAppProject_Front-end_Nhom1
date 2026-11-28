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

/** Shared helpers for tests connected to the isolated, real local API. */
public abstract class LiveBackendTestSupport {
    protected static final String FIXTURE_PASSWORD = "LiveTestPassword123";
    protected static final String NEW_FIXTURE_PASSWORD = "LiveTestPassword456";
    protected static final String CONTROL = "http://10.0.2.2:18082";
    protected Context context;
    protected String username, email, phone;

    protected static class Result {
        int status;
        JSONObject json;
        org.json.JSONArray array;
    }
    protected JSONObject json(String... pairs) throws Exception {
        JSONObject value = new JSONObject();
        for (int i = 0; i < pairs.length; i += 2) value.put(pairs[i], pairs[i + 1]);
        return value;
    }
    protected Result request(String base, String path, String method, JSONObject body, String token) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)new URL(base + path).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        connection.setRequestMethod(method);
        if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            try (java.io.OutputStream output = connection.getOutputStream()) {
                output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        Result result = new Result();
        result.status = connection.getResponseCode();
        java.io.InputStream stream = result.status < 400 ? connection.getInputStream() : connection.getErrorStream();
        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        if (stream != null) try (java.io.InputStream input = stream) {
            byte[] buffer = new byte[4096]; int length;
            while ((length = input.read(buffer)) != -1) data.write(buffer, 0, length);
        }
        connection.disconnect();
        String text = new String(data.toByteArray(), StandardCharsets.UTF_8);
        if (text.trim().startsWith("[")) {
            result.array = new org.json.JSONArray(text);
            result.json = new JSONObject();
        } else result.json = text.isEmpty() ? new JSONObject() : new JSONObject(text);
        return result;
    }
    protected Result api(String path, JSONObject body) throws Exception {
        return request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), path, "POST", body, null);
    }
    protected Result control(String path, JSONObject body) throws Exception {
        return request(CONTROL, path, body == null ? "GET" : "POST", body, null);
    }
    protected Result login(String identifier, String password) throws Exception {
        return api("/api/auth/login", json("identifier", identifier, "password", password));
    }
    protected void registerFixture() throws Exception {
        Result result = api("/api/auth/register", json("username", username, "email", email,
                "phone_number", phone, "full_name", "Live Test User", "password", FIXTURE_PASSWORD));
        assertEquals("Register fixture", 201, result.status);
    }
    protected JSONObject mailbox() throws Exception {
        return control("/mailbox?email=" + URLEncoder.encode(email, "UTF-8"), null).json;
    }
    protected String sendOtp() throws Exception {
        assertEquals(200, api("/api/auth/forgot-password", json("identifier", email)).status);
        return mailbox().getString("otp");
    }
    protected Result verify(String otp) throws Exception {
        return api("/api/auth/verify-otp", json("identifier", email, "otp", otp));
    }
    protected void main(Runnable work) { InstrumentationRegistry.getInstrumentation().runOnMainSync(work); }
    protected void input(Activity activity, int id, String text) { ((EditText)activity.findViewById(id)).setText(text); }
    protected <T extends Activity> T screen(Class<T> type) throws Exception {
        AtomicReference<T> current = new AtomicReference<>();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> {
                for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                    if (type.isInstance(a) && !a.isFinishing()) current.set(type.cast(a));
            });
            if (current.get() != null) return current.get();
            Thread.sleep(50);
        }
        java.util.List<String> active = new java.util.ArrayList<>();
        main(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                active.add(activity.getClass().getSimpleName());
        });
        throw new AssertionError("Screen did not open: " + type.getSimpleName() + "; active=" + active
                + "; sessionPresent=" + SessionManager.hasAccessToken(context));
    }
    protected void ready(Activity activity, int button) throws Exception {
        AtomicBoolean enabled = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> enabled.set(activity.findViewById(button).isEnabled()));
            if (enabled.get()) return;
            Thread.sleep(50);
        }
        fail("Request did not complete");
    }
    @Before public void setup() throws Exception {
        Assume.assumeTrue("Requires real local test backend", BuildConfig.API_BASE_URL.contains(":18081/"));
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionManager.clear(context);
        long id = Math.abs(System.nanoTime());
        username = "live" + id;
        email = username + "@example.com";
        phone = "09" + String.format(java.util.Locale.ROOT, "%08d", id % 100000000);
        assertEquals(200, request(BuildConfig.API_BASE_URL.replaceAll("/$", ""), "/health", "GET", null, null).status);
    }
    @After public void cleanup() {
        if (context == null) return;
        main(() -> {
            for (Activity a : new ArrayList<>(ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))) a.finish();
        });
        SessionManager.clear(context);
    }

    protected <T extends Activity> T rotateLandscape(Class<T> type) throws Exception {
        T previous=screen(type);
        main(()->previous.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
        long until=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(12);
        while(System.nanoTime()<until){
            T current=screen(type);
            java.util.concurrent.atomic.AtomicBoolean rotated=new java.util.concurrent.atomic.AtomicBoolean();
            main(()->rotated.set(current!=previous && current.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE));
            if(rotated.get())return current;
            Thread.sleep(50);
        }
        throw new AssertionError("Activity did not recreate in landscape");
    }

}
