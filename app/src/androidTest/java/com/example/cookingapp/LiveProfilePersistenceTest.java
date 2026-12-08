package com.example.cookingapp;

import static org.junit.Assert.*;
import android.app.Activity;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.*;
import org.junit.runner.RunWith;

/** Run saveProfile, force-stop the app, then run loadAfterProcessRestart. */
@RunWith(AndroidJUnit4.class)
public class LiveProfilePersistenceTest extends LiveBackendTestSupport {
    private String phase;
    @Before @Override public void setup() throws Exception {
        phase = InstrumentationRegistry.getArguments().getString("LIVE_PERSISTENCE_PHASE", "");
        Assume.assumeTrue(BuildConfig.API_BASE_URL.contains(":18081/") && !phase.isEmpty());
        if (phase.equals("save")) super.setup();
        else context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    }
    @After @Override public void cleanup() {
        if (context == null) return;
        main(() -> {
            for (Activity a : new ArrayList<>(ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))) a.finish();
        });
        if ("load".equals(phase)) {
            SessionManager.clear(context);
            context.getSharedPreferences("live_profile_persistence", 0).edit().clear().commit();
        }
    }
    private void waitName(Frame25MyProfileActivity profile) throws Exception {
        AtomicBoolean ready = new AtomicBoolean();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (System.nanoTime() < end) {
            main(() -> ready.set("Persisted Profile Name".contentEquals(((TextView)profile.findViewById(R.id.tvProfileFullName)).getText())));
            if (ready.get()) return;
            Thread.sleep(50);
        }
        fail("Saved profile was not loaded");
    }
    @Test public void saveProfile() throws Exception {
        Assume.assumeTrue("save".equals(phase));
        registerFixture();
        SessionManager.saveAccessToken(context, login(email, FIXTURE_PASSWORD).json.getString("access_token"));
        try (ActivityScenario<Frame26BioActivity> scenario = ActivityScenario.launch(Frame26BioActivity.class)) {
            Frame26BioActivity editor = screen(Frame26BioActivity.class);
            ready(editor, R.id.btnSubmit);
            main(() -> {
                input(editor, R.id.edtFullname, "Persisted Profile Name");
                input(editor, R.id.edtBio, "Persisted profile bio");
                editor.findViewById(R.id.btnSubmit).performClick();
            });
            ready(editor, R.id.btnSubmit);
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
            AtomicBoolean closed = new AtomicBoolean();
            while (!closed.get() && System.nanoTime() < end) {
                main(() -> closed.set(editor.isFinishing() || editor.isDestroyed()));
                if (!closed.get()) Thread.sleep(50);
            }
            assertTrue("Profile edit did not finish", closed.get());
        }
        context.getSharedPreferences("live_profile_persistence", 0).edit()
                .putInt("saved_pid", android.os.Process.myPid()).commit();
        assertTrue(SessionManager.hasAccessToken(context));
    }
    @Test public void loadAfterProcessRestart() throws Exception {
        Assume.assumeTrue("load".equals(phase));
        int originalPid = context.getSharedPreferences("live_profile_persistence", 0).getInt("saved_pid", -1);
        assertTrue("Save phase did not run", originalPid > 0);
        assertNotEquals("App process did not restart", originalPid, android.os.Process.myPid());
        assertTrue("Session was lost on restart", SessionManager.hasAccessToken(context));
        // No login call: this uses the normal saved session in a newly started process.
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            Frame25MyProfileActivity profile = screen(Frame25MyProfileActivity.class);
            waitName(profile);
            main(() -> assertEquals("Persisted profile bio", ((TextView)profile.findViewById(R.id.tvProfileBio)).getText().toString()));
        }
    }
}
