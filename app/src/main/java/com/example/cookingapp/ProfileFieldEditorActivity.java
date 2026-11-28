package com.example.cookingapp;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

/** Loads the current profile and patches only the edited field. */
public abstract class ProfileFieldEditorActivity extends Activity {
    protected EditText input;
    private View saveButton;
    private ProfileRepository repository;
    private String original;
    private boolean busy;
    private String draft;

    protected abstract int layout();
    protected abstract int inputId();
    protected abstract int saveId();
    protected abstract String value(Profile profile);
    protected abstract String normalize(String text);
    protected abstract String validationError(String text);
    protected abstract UpdateProfileRequest update(String text);
    protected abstract String successMessage();
    protected boolean equivalent(String first, String second) { return first.equals(second); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(layout());
        if (!SessionManager.requireAuthenticated(this)) return;
        input = findViewById(inputId());
        saveButton = findViewById(saveId());
        repository = ProfileRepository.getInstance(this);
        draft = state == null ? null : state.getString("profile_draft");
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        saveButton.setOnClickListener(v -> { if (original == null) load(); else submit(); });
        load();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        if (input != null) state.putString("profile_draft", input.getText().toString());
        super.onSaveInstanceState(state);
    }

    private void load() {
        setBusy(true);
        repository.getProfile(new ProfileRepository.ApiCallback<Profile>() {
            @Override public void onSuccess(Profile profile) {
                if (isFinishing() || isDestroyed()) return;
                original = normalize(value(profile) == null ? "" : value(profile));
                input.setText(draft == null ? original : draft);
                draft = null;
                setBusy(false);
            }
            @Override public void onError(ProfileRepository.ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                ProfileActivitySupport.handleError(ProfileFieldEditorActivity.this, error);
            }
        });
    }

    private void submit() {
        if (busy) return;
        String text = normalize(input.getText().toString());
        String error = validationError(text);
        if (error != null) {
            input.setError(error);
            input.requestFocus();
            return;
        }
        if (equivalent(text, original)) {
            Toast.makeText(this, "Thông tin chưa thay đổi", Toast.LENGTH_SHORT).show();
            return;
        }
        setBusy(true);
        repository.updateProfile(update(text), new ProfileRepository.ApiCallback<Profile>() {
            @Override public void onSuccess(Profile profile) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(ProfileFieldEditorActivity.this, successMessage(), Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }
            @Override public void onError(ProfileRepository.ApiError error) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                ProfileActivitySupport.handleError(ProfileFieldEditorActivity.this, error);
            }
        });
    }

    private void setBusy(boolean value) {
        busy = value;
        saveButton.setEnabled(!value);
        saveButton.setAlpha(value ? 0.55f : 1f);
        input.setEnabled(!value && original != null);
    }
}
