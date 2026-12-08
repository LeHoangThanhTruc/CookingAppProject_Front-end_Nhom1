
package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public final class AiFloatingButtonManager {

    private static final String BUTTON_TAG =
            "PANDA_AI_FLOATING_BUTTON";

    private static final int BUTTON_SIZE_DP = 56;

    private static final int EDGE_MARGIN_DP = 12;

    private static final int BOTTOM_MARGIN_DP = 88;

    // Vị trí tương đối của nút AI trên màn hình.
    private static float positionX = 1f;

    private static float positionY = 1f;

    private static boolean hasSavedPosition = false;

    private AiFloatingButtonManager() {
    }

    // ==========================================
    // 1. KIỂM TRA ACTIVITY ĐƯỢC HIỂN THỊ AI
    // ==========================================

    public static boolean shouldShow(Activity activity) {

        if (activity == null
                || activity.isFinishing()
                || activity.isDestroyed()) {

            return false;
        }

        if (SessionManager.getCurrentUserId(activity) <= 0) {

            return false;
        }

        String activityName =
                activity.getClass().getSimpleName();

        switch (activityName) {

            case "WelcomeActivity":
            case "LoginActivity":
            case "RegisterActivity":
            case "ForgotPasswordActivity":
            case "ResetPasswordActivity":
            case "Frame18EnterGmailOTP":
            case "Frame23EnterCurrentPassword":
            case "AiAssistantActivity":

                return false;

            default:

                return true;
        }
    }

    // ==========================================
    // 2. GẮN NÚT AI VÀO ACTIVITY
    // ==========================================

    public static void attach(Activity activity) {

        if (!shouldShow(activity)) {

            detach(activity);

            return;
        }

        ViewGroup content = activity.findViewById(
                android.R.id.content
        );

        if (!(content instanceof FrameLayout)) {

            return;
        }

        FrameLayout root = (FrameLayout) content;

        View existingButton =
                root.findViewWithTag(BUTTON_TAG);

        if (existingButton != null) {

            existingButton.bringToFront();

            return;
        }

        int buttonSize = dp(activity, BUTTON_SIZE_DP);

        ImageView button = new ImageView(activity);

        button.setTag(BUTTON_TAG);

        button.setImageResource(
                R.drawable.face_panda
        );

        button.setBackgroundResource(
                R.drawable.bg_circle_white
        );

        button.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        int padding = dp(activity, 7);

        button.setPadding(
                padding,
                padding,
                padding,
                padding
        );

        button.setElevation(dp(activity, 8));

        button.setClickable(true);

        button.setFocusable(true);

        button.setContentDescription(
                "Mở trợ lý Panda AI"
        );

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(
                        buttonSize,
                        buttonSize
                );

        params.gravity = Gravity.TOP | Gravity.LEFT;

        button.setVisibility(View.INVISIBLE);

        root.addView(button, params);

        button.bringToFront();

        // Nhấn nút để mở màn hình AI.
        button.setOnClickListener(v -> {

            if (!shouldShow(activity)) {

                detach(activity);

                return;
            }

            Intent intent = new Intent(
                    activity,
                    AiAssistantActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            activity.startActivity(intent);
        });

        // Thiết lập kéo thả.
        setupDrag(activity, root, button);

        // Chờ layout đo xong kích thước.
        root.post(() -> {

            if (button.getParent() != root) {
                return;
            }

            restorePosition(activity, root, button);

            updateKeyboardVisibility(root, button);
        });

        // Cập nhật vị trí khi kích thước màn hình thay đổi.
        View.OnLayoutChangeListener layoutListener =
                (v, left, top, right, bottom,
                 oldLeft, oldTop, oldRight, oldBottom) -> {

                    if (button.getParent() != root) {
                        return;
                    }

                    restorePosition(
                            activity,
                            root,
                            button
                    );

                    updateKeyboardVisibility(
                            root,
                            button
                    );
                };

        root.addOnLayoutChangeListener(layoutListener);

        // Gỡ listener khi nút AI bị loại bỏ.
        button.addOnAttachStateChangeListener(
                new View.OnAttachStateChangeListener() {

                    @Override
                    public void onViewAttachedToWindow(
                            View v
                    ) {
                    }

                    @Override
                    public void onViewDetachedFromWindow(
                            View v
                    ) {

                        root.removeOnLayoutChangeListener(
                                layoutListener
                        );
                    }
                }
        );
    }

    // ==========================================
    // 3. GỠ NÚT AI KHỎI ACTIVITY
    // ==========================================

    public static void detach(Activity activity) {

        if (activity == null) {
            return;
        }

        ViewGroup root = activity.findViewById(
                android.R.id.content
        );

        if (root == null) {
            return;
        }

        View button = root.findViewWithTag(BUTTON_TAG);

        if (button != null
                && button.getParent() instanceof ViewGroup) {

            ((ViewGroup) button.getParent())
                    .removeView(button);
        }
    }

    // ==========================================
    // 4. XÁC ĐỊNH VÙNG DI CHUYỂN AN TOÀN
    // ==========================================

    private static float[] getBounds(
            Activity activity,
            FrameLayout root,
            View button
    ) {

        int margin = dp(activity, EDGE_MARGIN_DP);

        int bottomMargin =
                dp(activity, BOTTOM_MARGIN_DP);

        int buttonWidth = button.getWidth() > 0
                ? button.getWidth()
                : dp(activity, BUTTON_SIZE_DP);

        int buttonHeight = button.getHeight() > 0
                ? button.getHeight()
                : dp(activity, BUTTON_SIZE_DP);

        WindowInsetsCompat windowInsets =
                ViewCompat.getRootWindowInsets(root);

        Insets bars = windowInsets == null
                ? Insets.NONE
                : windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout()
        );

        int[] rootLocation = new int[2];

        int[] decorLocation = new int[2];

        root.getLocationOnScreen(rootLocation);

        View decor = activity.getWindow().getDecorView();

        decor.getLocationOnScreen(decorLocation);

        int relativeLeft =
                rootLocation[0] - decorLocation[0];

        int relativeTop =
                rootLocation[1] - decorLocation[1];

        int relativeRight = Math.max(
                0,
                decor.getWidth()
                        - relativeLeft
                        - root.getWidth()
        );

        int relativeBottom = Math.max(
                0,
                decor.getHeight()
                        - relativeTop
                        - root.getHeight()
        );

        int safeLeft = Math.max(
                root.getPaddingLeft(),
                Math.max(0, bars.left - relativeLeft)
        );

        int safeTop = Math.max(
                root.getPaddingTop(),
                Math.max(0, bars.top - relativeTop)
        );

        int safeRight = Math.max(
                root.getPaddingRight(),
                Math.max(0, bars.right - relativeRight)
        );

        int safeBottom = Math.max(
                root.getPaddingBottom(),
                Math.max(0, bars.bottom - relativeBottom)
        );

        float minX = safeLeft + margin;

        float minY = safeTop + margin;

        float maxX = Math.max(
                minX,
                root.getWidth()
                        - buttonWidth
                        - safeRight
                        - margin
        );

        float maxY = Math.max(
                minY,
                root.getHeight()
                        - buttonHeight
                        - safeBottom
                        - bottomMargin
        );

        return new float[]{
                minX,
                minY,
                maxX,
                maxY
        };
    }

    // ==========================================
    // 5. KHÔI PHỤC VỊ TRÍ NÚT AI
    // ==========================================

    private static void restorePosition(
            Activity activity,
            FrameLayout root,
            View button
    ) {

        if (root.getWidth() <= 0
                || root.getHeight() <= 0) {

            return;
        }

        float[] bounds = getBounds(
                activity,
                root,
                button
        );

        float minX = bounds[0];
        float minY = bounds[1];
        float maxX = bounds[2];
        float maxY = bounds[3];

        if (!hasSavedPosition) {

            // Mặc định ở góc dưới bên phải.
            button.setX(maxX);

            button.setY(maxY);

        } else {

            button.setX(
                    minX + positionX * (maxX - minX)
            );

            button.setY(
                    minY + positionY * (maxY - minY)
            );
        }
    }

    // ==========================================
    // 6. LƯU VỊ TRÍ SAU KHI KÉO THẢ
    // ==========================================

    private static void savePosition(
            Activity activity,
            FrameLayout root,
            View button
    ) {

        float[] bounds = getBounds(
                activity,
                root,
                button
        );

        float width = bounds[2] - bounds[0];

        float height = bounds[3] - bounds[1];

        positionX = width > 0
                ? clamp(
                (button.getX() - bounds[0]) / width,
                0f,
                1f
        )
                : 1f;

        positionY = height > 0
                ? clamp(
                (button.getY() - bounds[1]) / height,
                0f,
                1f
        )
                : 1f;

        hasSavedPosition = true;
    }

    // ==========================================
    // 7. XỬ LÝ KÉO THẢ VÀ NHẤN NÚT
    // ==========================================

    private static void setupDrag(
            Activity activity,
            FrameLayout root,
            View button
    ) {

        int touchSlop =
                ViewConfiguration.get(activity)
                        .getScaledTouchSlop();

        button.setOnTouchListener(
                new View.OnTouchListener() {

                    private float downX;
                    private float downY;

                    private float startX;
                    private float startY;

                    private boolean dragging;

                    @Override
                    public boolean onTouch(
                            View view,
                            MotionEvent event
                    ) {

                        switch (event.getActionMasked()) {

                            case MotionEvent.ACTION_DOWN:

                                downX = event.getRawX();

                                downY = event.getRawY();

                                startX = view.getX();

                                startY = view.getY();

                                dragging = false;

                                root.requestDisallowInterceptTouchEvent(
                                        true
                                );

                                return true;

                            case MotionEvent.ACTION_MOVE:

                                float deltaX =
                                        event.getRawX() - downX;

                                float deltaY =
                                        event.getRawY() - downY;

                                if (!dragging
                                        && Math.hypot(
                                        deltaX,
                                        deltaY
                                ) > touchSlop) {

                                    dragging = true;
                                }

                                if (dragging) {

                                    float[] bounds =
                                            getBounds(
                                                    activity,
                                                    root,
                                                    view
                                            );

                                    view.setX(
                                            clamp(
                                                    startX + deltaX,
                                                    bounds[0],
                                                    bounds[2]
                                            )
                                    );

                                    view.setY(
                                            clamp(
                                                    startY + deltaY,
                                                    bounds[1],
                                                    bounds[3]
                                            )
                                    );
                                }

                                return true;

                            case MotionEvent.ACTION_UP:

                                root.requestDisallowInterceptTouchEvent(
                                        false
                                );

                                if (dragging) {

                                    savePosition(
                                            activity,
                                            root,
                                            view
                                    );

                                } else {

                                    view.performClick();
                                }

                                dragging = false;

                                return true;

                            case MotionEvent.ACTION_CANCEL:

                                root.requestDisallowInterceptTouchEvent(
                                        false
                                );

                                if (dragging) {

                                    savePosition(
                                            activity,
                                            root,
                                            view
                                    );
                                }

                                dragging = false;

                                return true;

                            default:

                                return true;
                        }
                    }
                }
        );
    }

    // ==========================================
    // 8. ẨN NÚT KHI BÀN PHÍM XUẤT HIỆN
    // ==========================================

    private static void updateKeyboardVisibility(
            FrameLayout root,
            View button
    ) {

        WindowInsetsCompat insets =
                ViewCompat.getRootWindowInsets(root);

        boolean keyboardVisible =
                insets != null
                        && insets.isVisible(
                        WindowInsetsCompat.Type.ime()
                );

        button.setVisibility(
                keyboardVisible
                        ? View.INVISIBLE
                        : View.VISIBLE
        );
    }

    // ==========================================
    // 9. HÀM HỖ TRỢ
    // ==========================================

    public static void resetPosition() {

        positionX = 1f;

        positionY = 1f;

        hasSavedPosition = false;
    }

    private static float clamp(
            float value,
            float min,
            float max
    ) {

        return Math.max(
                min,
                Math.min(max, value)
        );
    }

    private static int dp(
            Activity activity,
            float value
    ) {

        return Math.round(
                value * activity.getResources()
                        .getDisplayMetrics().density
        );
    }
}
