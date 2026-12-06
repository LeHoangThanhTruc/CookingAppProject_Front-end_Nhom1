package com.example.cookingapp;

import java.util.List;
import java.util.Map;

public class CatalogRecipeDetailResponse
        extends ApiService.SearchRecipeItem {

    public int id;

    public List<Ingredient> ingredients;
    public List<Media> ingredient_media;
    public List<Step> steps;

    public Map<String, Integer> rating_distribution;

    public MyReview my_review;

    public static class Ingredient {
        public int id;
        public String name;
        public double amount;
        public String unit;
        public int sort_order;
    }

    public static class Media {
        public int id;
        public String media_url;
        public String media_type;
        public int sort_order;
    }

    public static class Step {
        public int id;
        public int step_number;
        public String instruction;
        public List<Media> media_list;
    }

    public static class MyReview {
        public int id;
        public int rating;
        public String content;
    }
}