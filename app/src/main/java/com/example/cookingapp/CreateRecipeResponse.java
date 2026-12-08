package com.example.cookingapp;

public class CreateRecipeResponse {

    private String status;
    private String message;
    private int post_id;
    private String post_type;
    private String privacy;

    public String getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }

    public int getPostId() {
        return post_id;
    }

    public String getPostType() {
        return post_type;
    }

    public String getPrivacy() {
        return privacy;
    }
}