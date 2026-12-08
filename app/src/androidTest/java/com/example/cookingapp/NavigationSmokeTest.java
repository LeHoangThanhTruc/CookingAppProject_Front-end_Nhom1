package com.example.cookingapp;

import static org.junit.Assert.*;
import android.content.ComponentName;
import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class NavigationSmokeTest {
    @Test public void retiredScreensAreNotRegistered() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (String screen : new String[]{"Frame8Language","Frame9Contactus","Frame20SelectAMethod","Frame21OTPZalo","Frame22OTPSDT","Frame24OtherProfileActivity","Frame28FollowingActivity","Frame29MessagesActivity","Frame30ChatDetailActivity","Frame33NotificationsActivity","Frame34OtherBioActivity"}) {
            try {
                context.getPackageManager().getActivityInfo(new ComponentName(context.getPackageName(),
                        context.getPackageName() + "." + screen), android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
                fail("Retired screen is still registered: " + screen);
            } catch (android.content.pm.PackageManager.NameNotFoundException expected) {
                // A deleted Activity must not be registered, even as disabled.
            }
        }
    }

    @Test public void removedControlsAreAbsentFromSurvivingScreens() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionManager.saveAccessToken(context, "test-session");
        try (ActivityScenario<Frame7SettingActivity> scenario = ActivityScenario.launch(Frame7SettingActivity.class)) {
            scenario.onActivity(activity -> {
                assertRemoved(activity, "btnLanguage");
                assertRemoved(activity, "btnSupport");
                assertNotNull(activity.findViewById(R.id.btnProfile));
                assertNotNull(activity.findViewById(R.id.btnActivity));
            });
        }
        try (ActivityScenario<LoginActivity> scenario = ActivityScenario.launch(LoginActivity.class)) {
            scenario.onActivity(activity -> {
                assertRemoved(activity, "btnLogInUsingFacebook");
                assertNotNull(activity.findViewById(R.id.btnLogInUsingGoogle));
                assertNotNull(activity.findViewById(R.id.tvForgotPassword));
            });
        }
    }
    private static void assertRemoved(android.app.Activity activity, String name) {
        int id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
        assertTrue(name + " still exists on screen", id == 0 || activity.findViewById(id) == null);
    }
}
