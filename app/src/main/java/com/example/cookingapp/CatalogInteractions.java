package com.example.cookingapp;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import java.util.*;
import java.io.*;
import okhttp3.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CatalogInteractions  {
    public static class Item {
        public int id, rating, like_count, dislike_count;
        public Integer parent_id;
        public String content, created_at, my_reaction;
        public boolean is_owner;
        public Author author;
        public List<CatalogRecipeDetailResponse.Media> media_list;
    }
    public static class Author { public String username, full_name, avatar_url; }
    public static class Page { public int total; public List<Item> data; }
    public static class Reaction { public String reaction_type; Reaction(String value){reaction_type=value;} }
}
