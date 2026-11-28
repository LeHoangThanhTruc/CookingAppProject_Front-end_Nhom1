package com.example.cookingapp;

public final class EmailChangeModels {
    private EmailChangeModels() { }
    public static class Flow {
        public String flow_id, stage, email_target;
        public int retry_after_seconds;
    }
    public static class NewEmail {
        public final String new_email;
        public final boolean newsletter_opt_in;
        public NewEmail(String email, boolean newsletter) { new_email = email; newsletter_opt_in = newsletter; }
    }
    public static class Code {
        public final String otp;
        public Code(String value) { otp = value; }
    }
}
