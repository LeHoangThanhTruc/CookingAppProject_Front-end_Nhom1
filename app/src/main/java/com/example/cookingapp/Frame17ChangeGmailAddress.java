package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

public class Frame17ChangeGmailAddress extends AppCompatActivity {
    private EditText email;
    private CheckBox newsletter;
    private View next;
    private String currentEmail, flowId;
    private boolean verified, busy;
    private ApiService api;
    private final ActivityResultLauncher<Intent> otp = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    String stage = result.getData().getStringExtra("EMAIL_STAGE");
                    if ("DONE".equals(stage)) { flowId = null; setResult(RESULT_OK); finish(); return; }
                    if ("VERIFIED".equals(stage)) {
                        verified = true;
                        email.setText("");
                        render();
                        return;
                    }
                }
                cancelFlow();
                verified = false;
                render();
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_change_gmail_address);
        if (!SessionManager.requireAuthenticated(this)) return;
        email = findViewById(R.id.etNewEmail);
        newsletter = findViewById(R.id.cbNewsletter);
        next = findViewById(R.id.btnNext);
        api = EmailChangeApi.service(this);
        if (state != null) {
            flowId = state.getString("email_flow");
            verified = state.getBoolean("email_verified");
        }
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.layoutNewsletter).setOnClickListener(v -> {
            if (newsletter.isEnabled()) newsletter.setChecked(!newsletter.isChecked());
        });
        next.setOnClickListener(v -> proceed());
        loadProfile(state == null);
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("email_flow", flowId);
        state.putBoolean("email_verified", verified);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        if (isFinishing()) cancelFlow();
        super.onDestroy();
    }
    private void cancelFlow() {
        if (flowId != null) EmailChangeApi.cancel(this, flowId);
        flowId = null;
    }
    private void render() {
        if (email == null) return;
        email.setEnabled(verified && !busy);
        newsletter.setEnabled(verified && !busy);
        next.setEnabled(!busy);
        next.setAlpha(busy ? 0.55f : 1f);
        ((TextView)findViewById(R.id.tvNext)).setText(verified ? "Gửi mã tới email mới" : "Xác minh email hiện tại");
        email.setHint(verified ? "Địa chỉ email mới" : "Email hiện tại");
        if (!verified) email.setText(currentEmail == null ? "" : currentEmail);
    }
    private void loadProfile(boolean initial) {
        busy = true;
        render();
        ProfileRepository.getInstance(this).getProfile(new ProfileRepository.ApiCallback<Profile>() {
            @Override public void onSuccess(Profile profile) {
                if (isFinishing() || isDestroyed()) return;
                currentEmail = profile.getEmail();
                if (initial) newsletter.setChecked(profile.isNewsletterOptIn());
                busy = false;
                render();
            }
            @Override public void onError(ProfileRepository.ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                render();
                ProfileActivitySupport.handleError(Frame17ChangeGmailAddress.this, error);
            }
        });
    }
    private void proceed() {
        if (busy) return;
        if (currentEmail == null) { loadProfile(false); return; }
        String target = email.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
        if (verified && (!Patterns.EMAIL_ADDRESS.matcher(target).matches() || target.length() > 100)) {
            email.setError("Địa chỉ email không hợp lệ");
            return;
        }
        if (verified && target.equalsIgnoreCase(currentEmail)) {
            email.setError("Email mới phải khác email hiện tại");
            return;
        }
        busy = true;
        render();
        retrofit2.Call<EmailChangeModels.Flow> call = verified
                ? api.requestNewEmail(flowId, new EmailChangeModels.NewEmail(target, newsletter.isChecked()))
                : api.startEmailChange();
        EmailChangeApi.send(call, new EmailChangeApi.Listener() {
            @Override public void success(EmailChangeModels.Flow flow) {
                if (isFinishing() || isDestroyed()) { EmailChangeApi.cancel(Frame17ChangeGmailAddress.this, flow.flow_id); return; }
                flowId = flow.flow_id;
                busy = false;
                render();
                Intent intent = new Intent(Frame17ChangeGmailAddress.this, Frame18EnterGmailOTP.class);
                intent.putExtra("EMAIL_CHANGE_FLOW", flow.flow_id);
                intent.putExtra("EMAIL_STAGE", flow.stage);
                intent.putExtra("EMAIL_TARGET", flow.email_target);
                intent.putExtra("EMAIL_RETRY_SECONDS", flow.retry_after_seconds);
                otp.launch(intent);
            }
            @Override public void error(String message) {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                render();
                Toast.makeText(Frame17ChangeGmailAddress.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
