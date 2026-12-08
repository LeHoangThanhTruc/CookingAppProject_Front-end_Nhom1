package com.example.cookingapp;

public class Frame19ChangePhoneNumber extends ProfileFieldEditorActivity {
    @Override protected int layout() { return R.layout.activity_change_phone_number; }
    @Override protected int inputId() { return R.id.etNewPhone; }
    @Override protected int saveId() { return R.id.btnNext; }
    @Override protected String value(Profile profile) { return profile.getPhoneNumber(); }
    @Override protected String normalize(String text) { return text.replaceAll("[\\s.()\\-]", "").trim(); }
    @Override protected String validationError(String text) {
        return text.matches("^\\+?[0-9]{8,15}$") ? null : "Số điện thoại phải gồm 8–15 chữ số, có thể bắt đầu bằng +";
    }
    @Override protected UpdateProfileRequest update(String text) { return new UpdateProfileRequest(null, text, null); }
    private String identity(String text) {
        if (text.startsWith("+84")) return "0" + text.substring(3);
        if (text.startsWith("84") && text.length() == 11) return "0" + text.substring(2);
        return text;
    }
    @Override protected boolean equivalent(String first, String second) { return identity(first).equals(identity(second)); }
    @Override protected String successMessage() { return "Đã cập nhật số điện thoại liên hệ"; }
}
