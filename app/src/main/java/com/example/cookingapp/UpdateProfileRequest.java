package com.example.cookingapp;

import com.google.gson.annotations.SerializedName;

public class UpdateProfileRequest {
    @SerializedName("full_name")
    private final String fullName;

    @SerializedName("phone_number")
    private final String phoneNumber;

    private final String bio;

    private final String username;

    public UpdateProfileRequest(String fullName, String phoneNumber, String bio) {
        this(fullName, phoneNumber, bio, null);
    }

    private UpdateProfileRequest(String fullName, String phoneNumber, String bio, String username) {
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.bio = bio;
        this.username = username;
    }

    public static UpdateProfileRequest withUsername(String username) {
        return new UpdateProfileRequest(null, null, null, username);
    }
}
