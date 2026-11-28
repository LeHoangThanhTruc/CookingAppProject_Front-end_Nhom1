package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

final class EmailChangeOtpController {
    private final Activity activity;
    private final String flow;
    private final EditText code;
    private final View next;
    private final TextView resend;
    private final ApiService api;
    private boolean busy;
    private long retryAt;
    private CountDownTimer timer;

    EmailChangeOtpController(Activity activity, Bundle state) {
        this.activity = activity;
        flow = activity.getIntent().getStringExtra("EMAIL_CHANGE_FLOW");
        code = activity.findViewById(R.id.edtOtp);
        next = activity.findViewById(R.id.btnNextOtp);
        resend = activity.findViewById(R.id.tvResendTimer);
        api = EmailChangeApi.service(activity);
        ((TextView)activity.findViewById(R.id.tvOtpDesc)).setText(
                "CURRENT".equals(activity.getIntent().getStringExtra("EMAIL_STAGE"))
                ? "Nhập mã gửi đến email hiện tại để xác nhận yêu cầu đổi email"
                : "Nhập mã gửi đến email mới để hoàn tất thay đổi");
        activity.findViewById(R.id.btnBack).setOnClickListener(v -> activity.finish());
        PasswordResetHelper.bindOtpInput(activity, code);
        next.setOnClickListener(v -> verify());
        retryAt = state == null ? SystemClock.elapsedRealtime() + activity.getIntent().getIntExtra("EMAIL_RETRY_SECONDS", 60) * 1000L
                : state.getLong("email_retry_at", SystemClock.elapsedRealtime());
        countdown();
    }
    void save(Bundle state) { state.putLong("email_retry_at", retryAt); }
    void destroy() { if (timer != null) timer.cancel(); }
    private boolean closed() { return activity.isFinishing() || activity.isDestroyed(); }
    private void setBusy(boolean value) {
        busy = value;
        next.setEnabled(!value);
        code.setEnabled(!value);
        resend.setEnabled(!value);
    }
    private void countdown() {
        if (timer != null) timer.cancel();
        long delay = retryAt - SystemClock.elapsedRealtime();
        if (delay <= 0) {
            resend.setText(R.string.ui_gui_lai_ma_xac_minh);
            resend.setOnClickListener(v -> resend());
            return;
        }
        resend.setOnClickListener(null);
        UiText.set(resend, R.string.ui_gui_lai_ma_sau_1_s_giay, ((delay + 999) / 1000));
        timer = new CountDownTimer(delay, 1000) {
            @Override public void onTick(long millis) { UiText.set(resend, R.string.ui_gui_lai_ma_sau_1_s_giay, ((millis + 999) / 1000)); }
            @Override public void onFinish() { countdown(); }
        }.start();
    }
    private void verify() {
        if (busy) return;
        String otp = code.getText().toString().trim();
        if (!otp.matches("[0-9]{6}")) { code.setError("Vui lòng nhập mã gồm 6 chữ số"); return; }
        setBusy(true);
        EmailChangeApi.send(api.verifyEmailChange(flow, new EmailChangeModels.Code(otp)), new EmailChangeApi.Listener() {
            @Override public void success(EmailChangeModels.Flow result) {
                if (closed()) return;
                activity.setResult(Activity.RESULT_OK, new Intent().putExtra("EMAIL_STAGE", result.stage));
                if ("DONE".equals(result.stage)) Toast.makeText(activity, "Đã cập nhật email", Toast.LENGTH_SHORT).show();
                activity.finish();
            }
            @Override public void error(String message) {
                if (closed()) return;
                setBusy(false);
                code.setError(message);
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
            }
        });
    }
    private void resend() {
        if (busy || SystemClock.elapsedRealtime() < retryAt) return;
        setBusy(true);
        EmailChangeApi.send(api.resendEmailChange(flow), new EmailChangeApi.Listener() {
            @Override public void success(EmailChangeModels.Flow result) {
                if (closed()) return;
                setBusy(false);
                code.setText("");
                retryAt = SystemClock.elapsedRealtime() + result.retry_after_seconds * 1000L;
                countdown();
                Toast.makeText(activity, "Đã gửi lại mã xác minh", Toast.LENGTH_SHORT).show();
            }
            @Override public void error(String message) {
                if (closed()) return;
                setBusy(false);
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
