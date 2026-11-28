package com.example.cookingapp;

public class Frame16ChangeAccountName extends ProfileFieldEditorActivity {
    @Override protected int layout() { return R.layout.activity_change_account_name; }
    @Override protected int inputId() { return R.id.etNewAccountName; }
    @Override protected int saveId() { return R.id.btnSaveName; }
    @Override protected String value(Profile profile) { return profile.getFullName(); }
    @Override protected String normalize(String text) { return text.trim(); }
    @Override protected String validationError(String text) {
        int length = text.codePointCount(0, text.length());
        return length < 3 || length > 30 ? "Tên hiển thị phải từ 3 đến 30 ký tự" : null;
    }
    @Override protected UpdateProfileRequest update(String text) { return new UpdateProfileRequest(text, null, null); }
    @Override protected String successMessage() { return "Đã cập nhật tên hiển thị"; }
}
