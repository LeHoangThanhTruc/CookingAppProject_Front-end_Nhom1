
package com.example.cookingapp;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;

public class PandaApplication extends Application
        implements Application.ActivityLifecycleCallbacks {

    private SharedPreferences authPreferences;

    private WeakReference<Activity> currentActivity =
            new WeakReference<>(null);

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    // ==========================================
    // 1. THEO DÕI THAY ĐỔI PHIÊN ĐĂNG NHẬP
    // ==========================================

    private final SharedPreferences
            .OnSharedPreferenceChangeListener
            authListener = (preferences, key) -> {

        if (key != null
                && !SessionManager.KEY_ACCESS_TOKEN.equals(key)) {

            return;
        }

        mainHandler.post(() -> {

            boolean authenticated =
                    AiChatSession.syncSession(this);

            Activity activity = currentActivity.get();

            if (!authenticated) {

                AiFloatingButtonManager.resetPosition();

                if (activity != null) {

                    AiFloatingButtonManager.detach(activity);

                    if (activity instanceof AiAssistantActivity) {

                        activity.finish();
                    }
                }

            } else if (activity != null) {

                refreshFloatingButton(activity);
            }
        });
    };

    // ==========================================
    // 2. KHỞI TẠO APPLICATION
    // ==========================================

    @Override
    public void onCreate() {

        super.onCreate();

        registerActivityLifecycleCallbacks(this);

        authPreferences = getSharedPreferences(
                SessionManager.PREFERENCES_NAME,
                Context.MODE_PRIVATE
        );

        authPreferences
                .registerOnSharedPreferenceChangeListener(
                        authListener
                );
    }

    // ==========================================
    // 3. CẬP NHẬT NÚT AI
    // ==========================================

    private void refreshFloatingButton(
            Activity activity
    ) {

        if (activity == null
                || activity.isFinishing()
                || activity.isDestroyed()) {

            return;
        }

        if (AiFloatingButtonManager.shouldShow(activity)) {

            AiFloatingButtonManager.attach(activity);

        } else {

            AiFloatingButtonManager.detach(activity);
        }
    }

    // ==========================================
    // 4. ACTIVITY LIFECYCLE CALLBACKS
    // ==========================================

    @Override
    public void onActivityCreated(
            Activity activity,
            Bundle savedInstanceState
    ) {
    }

    @Override
    public void onActivityStarted(
            Activity activity
    ) {
    }

    @Override
    public void onActivityResumed(
            Activity activity
    ) {

        currentActivity =
                new WeakReference<>(activity);

        AiChatSession.syncSession(this);

        refreshFloatingButton(activity);
    }

    @Override
    public void onActivityPaused(
            Activity activity
    ) {

        AiFloatingButtonManager.detach(activity);

        if (currentActivity.get() == activity) {

            currentActivity.clear();
        }
    }

    @Override
    public void onActivityStopped(
            Activity activity
    ) {
    }

    @Override
    public void onActivitySaveInstanceState(
            Activity activity,
            Bundle outState
    ) {
    }

    @Override
    public void onActivityDestroyed(
            Activity activity
    ) {

        AiFloatingButtonManager.detach(activity);

        if (currentActivity.get() == activity) {

            currentActivity.clear();
        }
    }
}
