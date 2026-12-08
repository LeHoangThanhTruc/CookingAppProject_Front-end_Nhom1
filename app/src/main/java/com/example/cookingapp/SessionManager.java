package com.example.cookingapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import android.util.Base64;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
public final class SessionManager {
    public static final String PREFERENCES_NAME = "auth_session";
    public static final String KEY_ACCESS_TOKEN = "access_token";
    private static boolean loginRedirected;

    private SessionManager() {
    }

    public static synchronized void saveAccessToken(Context context, String token) {
        loginRedirected = false;
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACCESS_TOKEN, token)
                .apply();
    }

    public static String getAccessToken(Context context) {
        return context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACCESS_TOKEN, null);
    }

    public static boolean hasAccessToken(Context context) {
        String token = getAccessToken(context);
        return token != null && !token.trim().isEmpty();
    }
    // Lấy ID tài khoản hiện tại từ JWT
// Chỉ sử dụng để điều chỉnh giao diện Frontend
    public static int getCurrentUserId(Context context) {

        String token = getAccessToken(context);

        if (token == null || token.trim().isEmpty()) {
            return 0;
        }

        try {

            String[] parts = token.split("\\.");

            if (parts.length != 3) {
                return 0;
            }

            byte[] decodedBytes = Base64.decode(
                    parts[1],
                    Base64.URL_SAFE
                            | Base64.NO_WRAP
                            | Base64.NO_PADDING
            );

            String payload = new String(
                    decodedBytes,
                    StandardCharsets.UTF_8
            );

            JSONObject json = new JSONObject(payload);

            long expiration = json.optLong("exp", 0);

            // Không sử dụng token đã hết hạn
            if (expiration <= System.currentTimeMillis() / 1000L) {
                return 0;
            }

            int userId = Integer.parseInt(
                    json.optString("sub", "0")
            );

            return userId > 0 ? userId : 0;

        } catch (Exception e) {
            return 0;
        }
    }
    public static void clear(Context context) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply();
    }

    public static boolean requireAuthenticated(Activity activity) {
        if (hasAccessToken(activity)) {
            return true;
        }
        Toast.makeText(activity, "Vui lòng đăng nhập để tiếp tục", Toast.LENGTH_SHORT).show();
        redirectToLogin(activity);
        return false;
    }

    public static void redirectToLogin(Activity activity) {
        openLogin(activity);
        activity.finish();
    }

    public static synchronized void onUnauthorized(Context context, String requestToken) {
        String currentToken = getAccessToken(context);
        // An old request must not discard a newer login session.
        if (!java.util.Objects.equals(requestToken, currentToken)) {
            return;
        }
        openLogin(context.getApplicationContext());
    }

    private static synchronized void openLogin(Context context) {
        if (loginRedirected) {
            return;
        }
        loginRedirected = true;
        clear(context);
        Intent intent = new Intent(context, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        new Handler(Looper.getMainLooper()).post(() -> context.startActivity(intent));
    }
}
