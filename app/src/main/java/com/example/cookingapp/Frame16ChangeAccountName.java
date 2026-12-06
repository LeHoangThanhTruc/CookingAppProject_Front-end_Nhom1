package com.example.cookingapp;

public class Frame16ChangeAccountName extends ProfileFieldEditorActivity {
    @Override protected int layout() { return R.layout.activity_change_account_name; }
    @Override protected int inputId() { return R.id.etNewAccountName; }
    @Override protected int saveId() { return R.id.btnSaveName; }
    @Override protected String value(Profile profile) { return profile.getUsername(); }
    @Override protected String normalize(String text) { return text.trim(); }
    @Override protected String validationError(String text) {
        if (!text.matches("[A-Za-z0-9_.]{3,50}")) return "Tên hiển thị phải dài 3-50 ký tự, chỉ gồm chữ không dấu, số, dấu gạch dưới và dấu chấm";
        if (text.matches("\\+?[0-9]{8,15}")) return "Tên hiển thị không được chỉ gồm số";
        return null;
    }
    @Override protected UpdateProfileRequest update(String text) { return UpdateProfileRequest.withUsername(text); }
    @Override protected String successMessage() { return "Đã cập nhật tên hiển thị"; }
}
