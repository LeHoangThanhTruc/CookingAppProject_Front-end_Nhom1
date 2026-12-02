package com.example.cookingapp;

public class RecipeUploadResponse {

    private String status;
    private String media_url;
    private String media_type;
    private long file_size;

    public String getStatus() {
        return status;
    }

    public String getMediaUrl() {
        return media_url;
    }

    public String getMediaType() {
        return media_type;
    }

    public long getFileSize() {
        return file_size;
    }
}