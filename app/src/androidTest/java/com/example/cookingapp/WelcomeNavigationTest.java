package com.example.cookingapp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;

/** The launcher is an interactive welcome page, followed by the login form. */
public class WelcomeNavigationTest {
    @Test public void launcherWelcomeOpensLogin() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionManager.clear(context);
        Intent launcher = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        assertNotNull(launcher);
        assertEquals(WelcomeActivity.class.getName(), launcher.getComponent().getClassName());
        try (ActivityScenario<WelcomeActivity> welcome = ActivityScenario.launch(WelcomeActivity.class)) {
            welcome.onActivity(activity -> activity.findViewById(R.id.btnStart).performClick());
            onView(withId(R.id.edtLoginIdentifier)).check(matches(isDisplayed()));
        }
    }
}
