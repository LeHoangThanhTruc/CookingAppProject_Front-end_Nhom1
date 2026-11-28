package com.example.cookingapp;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

@RunWith(AndroidJUnit4.class)
public class ProfileIntegrationTest {
    private MockWebServer server;
    private Context context;
    private volatile boolean updated;
    private volatile String sharedBody;
    private final AtomicBoolean friendRequested = new AtomicBoolean();
    private String me() { return "{\"id\":1,\"username\":\"owner\",\"full_name\":\"" + (updated ? "Updated Owner" : "Owner") + "\",\"email\":\"owner@example.com\",\"bio\":\"Owner bio\"}"; }
    @Before public void setUp() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionManager.saveAccessToken(context, "test-session");
        server = new MockWebServer();
        server.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest request) {
                String path = request.getPath();
                String body;
                if ("/api/profile/me".equals(path)) {
                    if ("PATCH".equals(request.getMethod())) updated = true;
                    body = me();
                } else if ("/api/profile/2".equals(path)) {
                    body = "{\"id\":2,\"username\":\"friend\",\"full_name\":\"Other User\",\"bio\":\"Other bio\"}";
                } else if ("/api/posts/10/share-to-feed".equals(path)) {
                    sharedBody = request.getBody().readUtf8();
                    body = "{}";
                } else if (path.endsWith("/posts")) {
                    body = "[{\"id\":10,\"post_type\":\"REGULAR\",\"caption\":\"Visible post\"}]";
                } else if ("/api/social/friends".equals(path)) {
                    body = "[{\"id\":2,\"username\":\"friend\",\"full_name\":\"Other User\"}]";
                } else if ("/api/social/friend-requests".equals(path)) {
                    friendRequested.set(request.getBody().readUtf8().contains("2"));
                    body = "{\"id\":1,\"status\":\"PENDING\"}";
                } else return new MockResponse().setResponseCode(404);
                return new MockResponse().setHeader("Content-Type", "application/json").setBody(body);
            }
        });
        server.start(18080);
    }
    @After public void tearDown() throws Exception { server.shutdown(); SessionManager.clear(context); }

    private void waitForName(ActivityScenario<Frame25MyProfileActivity> scenario, String expected) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        AtomicBoolean ready = new AtomicBoolean();
        while (System.nanoTime() < end) {
            scenario.onActivity(a -> ready.set(expected.contentEquals(((TextView)a.findViewById(R.id.tvProfileFullName)).getText())));
            if (ready.get()) return;
            Thread.sleep(50);
        }
        fail("Profile did not load: " + expected);
    }

    @Test public void ownerCanEditAndBackReturnsToSharedProfile() throws Exception {
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            waitForName(scenario, "Owner");
            scenario.onActivity(a -> {
                assertEquals(View.VISIBLE, a.findViewById(R.id.menu_bio).getVisibility());
                assertEquals(View.GONE, a.findViewById(R.id.button_add_friend).getVisibility());
                assertEquals(0, a.getResources().getIdentifier("menu_messages", "id", a.getPackageName()));
                assertEquals(0, a.getResources().getIdentifier("menu_following", "id", a.getPackageName()));
                assertEquals(0, a.getResources().getIdentifier("menu_notifications", "id", a.getPackageName()));
                a.findViewById(R.id.menu_bio).performClick();
            });
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.btnBack))
                    .perform(androidx.test.espresso.action.ViewActions.click());
            waitForName(scenario, "Owner");
        }
    }

    @Test public void otherProfileHidesOwnerActionsAndSendsCorrectFriendId() throws Exception {
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context, 2))) {
            waitForName(scenario, "Other User");
            scenario.onActivity(a -> {
                assertEquals(View.GONE, a.findViewById(R.id.menu_bio).getVisibility());
                assertEquals(View.GONE, a.findViewById(R.id.menu_create_recipe).getVisibility());
                assertEquals(View.VISIBLE, a.findViewById(R.id.button_add_friend).getVisibility());
                a.findViewById(R.id.button_add_friend).performClick();
            });
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!friendRequested.get() && System.nanoTime() < end) Thread.sleep(50);
            assertTrue(friendRequested.get());
        }
    }

    @Test public void explicitOwnerIdIsRecognizedAsOwner() throws Exception {
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context, 1))) {
            waitForName(scenario, "Owner");
            scenario.onActivity(a -> assertEquals(View.VISIBLE, a.findViewById(R.id.menu_create_recipe).getVisibility()));
        }
    }

    @Test public void newIntentSwitchesTargetWithoutKeepingOwnerControls() throws Exception {
        try (ActivityScenario<Frame25MyProfileActivity> scenario = ActivityScenario.launch(Frame25MyProfileActivity.createIntent(context))) {
            waitForName(scenario, "Owner");
            scenario.onActivity(a -> a.startActivity(Frame25MyProfileActivity.createIntent(a, 2)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)));
            waitForName(scenario, "Other User");
            scenario.onActivity(a -> assertEquals(View.GONE, a.findViewById(R.id.menu_bio).getVisibility()));
        }
    }
    @Test public void shareSheetOnlySendsToPersonalFeed() throws Exception {
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            scenario.onActivity(a -> new ShareBottomSheetDialogFragment(10).show(a.getSupportFragmentManager(), "share"));
            AtomicBoolean ready = new AtomicBoolean();
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!ready.get() && System.nanoTime() < end) {
                scenario.onActivity(a -> {
                    androidx.fragment.app.Fragment fragment = a.getSupportFragmentManager().findFragmentByTag("share");
                    ready.set(fragment != null && fragment.getView() != null);
                });
                if (!ready.get()) Thread.sleep(50);
            }
            assertTrue("Share sheet did not open", ready.get());
            scenario.onActivity(a -> {
                View sheet = a.getSupportFragmentManager().findFragmentByTag("share").requireView();
                assertEquals(0, a.getResources().getIdentifier("rvFriendsList", "id", a.getPackageName()));
                assertEquals(0, a.getResources().getIdentifier("btnSendMessage", "id", a.getPackageName()));
                ((android.widget.EditText)sheet.findViewById(R.id.etShareCaption)).setText("A shared meal");
                sheet.findViewById(R.id.btnShareNow).performClick();
            });
            AtomicBoolean dismissed = new AtomicBoolean();
            end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!dismissed.get() && System.nanoTime() < end) {
                scenario.onActivity(a -> dismissed.set(a.getSupportFragmentManager().findFragmentByTag("share") == null));
                if (!dismissed.get()) Thread.sleep(50);
            }
            assertTrue("Successful share did not close the sheet", dismissed.get());
            assertNotNull(sharedBody);
            org.json.JSONObject body = new org.json.JSONObject(sharedBody);
            assertEquals("A shared meal", body.getString("caption"));
            assertEquals("PUBLIC", body.getString("privacy"));
            assertEquals(2, body.length());
        }
    }
}
